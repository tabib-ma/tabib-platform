# notification-service

Envoie les emails à partir des événements. Style **hexagonal léger** : un domaine minuscule, des adaptateurs
pour Kafka, SMTP et Thymeleaf. Aucune API publique.
Contrats : `contracts/notification/email-context.schema.json`, `contracts/notification/event-mapping.json`,
`contracts/events/user-event.schema.json`, `contracts/events/appointment-event.schema.json`.

## Packages

```
com.teleconsult.notification
├── domain
│   ├── model      Notification, NotificationStatus, Channel, Recipient, EmailContext, TemplateName
│   ├── exception  NotificationErrorCode, NotificationException
│   └── port       NotificationSender, TemplateRenderer, RecipientDirectory, NotificationRepository
├── application
│   └── command    NotifyParticipantsHandler, RecipientProjectionHandler, NotificationPlanFactory
└── infrastructure
    ├── messaging   AppointmentEventsConsumer, UserEventsConsumer
    ├── mail        SmtpNotificationSender, ThymeleafTemplateRenderer
    └── persistence JpaNotificationAdapter, JpaRecipientDirectory
```

## Diagramme de classes

```mermaid
classDiagram
  class Notification {
    <<entity>>
    +UUID id
    +UUID eventId
    +UUID recipientId
    +TemplateName template
    +NotificationStatus status
    +int attempts
    +markSent(Instant at)
    +markFailed(String error)
  }
  class NotificationStatus {
    <<enumeration>>
    PENDING
    SENT
    FAILED
  }
  class Recipient {
    <<record>>
    +UUID userId
    +String displayName
    +String email
    +boolean active
  }
  class EmailContext {
    <<record>>
  }
  class NotificationPlanFactory {
    +planFor(String eventType) NotificationPlan
  }
  class NotificationPlan {
    <<record>>
    +TemplateName template
    +Set~RecipientRole~ recipients
  }
  class NotifyParticipantsHandler {
    +handle(AppointmentEventView event)
  }
  class RecipientProjectionHandler {
    +handle(UserEventView event)
  }
  class NotificationSender {
    <<port>>
    +send(Recipient to, String subject, String html)
  }
  class TemplateRenderer {
    <<port>>
    +render(EmailContext context) RenderedEmail
  }
  class RecipientDirectory {
    <<port>>
    +find(UUID userId) Optional~Recipient~
    +upsert(Recipient recipient)
  }
  class NotificationRepository {
    <<port>>
    +existsFor(UUID eventId, UUID recipientId) boolean
    +save(Notification notification)
  }
  class SmtpNotificationSender {
    <<adapter>>
  }
  class ThymeleafTemplateRenderer {
    <<adapter>>
  }
  class AppointmentEventsConsumer
  class UserEventsConsumer
  class IdempotentEventHandler~T~ {
    <<abstract>>
  }

  Notification --> NotificationStatus
  NotifyParticipantsHandler --> NotificationPlanFactory
  NotificationPlanFactory --> NotificationPlan
  NotifyParticipantsHandler --> RecipientDirectory
  NotifyParticipantsHandler --> TemplateRenderer
  NotifyParticipantsHandler --> NotificationSender
  NotifyParticipantsHandler --> NotificationRepository
  RecipientProjectionHandler --> RecipientDirectory
  SmtpNotificationSender ..|> NotificationSender
  ThymeleafTemplateRenderer ..|> TemplateRenderer
  AppointmentEventsConsumer --|> IdempotentEventHandler
  UserEventsConsumer --|> IdempotentEventHandler
  AppointmentEventsConsumer --> NotifyParticipantsHandler
  UserEventsConsumer --> RecipientProjectionHandler
  TemplateRenderer ..> EmailContext
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Template Method | `AppointmentEventsConsumer`, `UserEventsConsumer` | Idempotence par `eventId` (starter) |
| Factory Method | `NotificationPlanFactory.planFor()` | Lit `event-mapping.json` : type d'événement → modèle et destinataires |
| Strategy | `NotificationSender` (SMTP aujourd'hui, SMS plus tard) | Changer de canal = un nouvel adaptateur |
| Adapter | `SmtpNotificationSender` (Mailpit en dev, Brevo en prod), `ThymeleafTemplateRenderer` | Le domaine ignore SMTP et Thymeleaf |
| Projection | `RecipientDirectory` alimenté par `user-events` | Aucun appel à auth-service pour connaître un email |

## Règles

- Une seule ligne `notifications` par (eventId, destinataire) : un événement rejoué n'envoie pas deux emails.
- Échec SMTP : retry exponentiel 3 fois, puis `FAILED` ; l'événement part en DLQ seulement si l'erreur n'est pas liée au destinataire.
- `EmailContext` ne contient jamais le motif (contre-exemple `motif-dans-email`).
