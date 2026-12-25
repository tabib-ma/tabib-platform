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
│   └── command    NotifyParticipantsHandler, RecipientProjectionHandler, TemplateFactory
└── infrastructure
    ├── messaging   AppointmentEventsListener, UserEventsListener
    ├── mail        SmtpNotificationSender, ThymeleafTemplateRenderer
    ├── persistence JpaNotificationAdapter, JpaRecipientDirectory
    └── config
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
  class TemplateFactory {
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
  class AppointmentEventsListener
  class UserEventsListener
  class IdempotentEventHandler~T~ {
    <<abstract>>
  }

  Notification --> NotificationStatus
  NotifyParticipantsHandler --> TemplateFactory
  TemplateFactory --> NotificationPlan
  NotifyParticipantsHandler --> RecipientDirectory
  NotifyParticipantsHandler --> TemplateRenderer
  NotifyParticipantsHandler --> NotificationSender
  NotifyParticipantsHandler --> NotificationRepository
  RecipientProjectionHandler --> RecipientDirectory
  SmtpNotificationSender ..|> NotificationSender
  ThymeleafTemplateRenderer ..|> TemplateRenderer
  AppointmentEventsListener --|> IdempotentEventHandler
  UserEventsListener --|> IdempotentEventHandler
  AppointmentEventsListener --> NotifyParticipantsHandler
  UserEventsListener --> RecipientProjectionHandler
  TemplateRenderer ..> EmailContext
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Template Method | `AppointmentEventsListener`, `UserEventsListener` | Idempotence par `eventId` (starter) |
| Factory Method | `TemplateFactory.planFor()` | Lit `event-mapping.json` : type d'événement → modèle et destinataires |
| Strategy | `NotificationSender` (SMTP aujourd'hui, SMS plus tard) | Changer de canal = un nouvel adaptateur |
| Adapter | `SmtpNotificationSender` (Mailpit en dev, Brevo en prod), `ThymeleafTemplateRenderer` | Le domaine ignore SMTP et Thymeleaf |
| Projection | `RecipientDirectory` alimenté par `user-events` | Aucun appel à auth-service pour connaître un email |

## Règles

- Une seule ligne `notifications` par (eventId, destinataire) : un événement rejoué n'envoie pas deux emails.
- Échec SMTP : 3 tentatives avec backoff, puis `FAILED`. L'événement part en DLQ seulement si le traitement lui-même échoue (destinataire introuvable, message illisible), comme au §8.4 du document.
- `EmailContext` ne contient jamais le motif (contre-exemple `motif-dans-email`).
- Les images d'un email partent avec lui : un modèle cite `cid:nom`, `SmtpNotificationSender` joint
  `mail/nom.png`. Aucune image externe, aucun SVG : Gmail et Outlook ne les affichent pas toujours.
