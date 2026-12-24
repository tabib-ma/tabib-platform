# appointment-service

Cœur métier : réservation, cycle de vie, téléconsultation. Style **hexagonal** (ADR-03), **CQRS niveau 1**
et **projection locale des horaires** (ADR-28) : aucun appel synchrone vers doctor-service pour réserver.
Contrats : `contracts/openapi/appointment-service.yaml`, `contracts/http/appointment/`,
`contracts/events/appointment-event.schema.json`, `contracts/errors/appointment-errors.json`.

## Écarts avec le code

Cette fiche décrit la cible. Le code de `dev` fait foi ; il diffère sur ces points :

| Fiche | Code |
| --- | --- |
| Projection des horaires, aucun appel synchrone (ADR-28) | `DoctorAvailabilityAdapter` appelle `GET /api/doctors/{id}/slots` à chaque réservation (2 s pour se connecter, 3 s pour lire). Pas de `DoctorScheduleProjection` ni de `DoctorEventsListener`. |
| — | `DoctorDirectoryPort` et son adaptateur lisent le nom du médecin en REST ; en cas d'échec, le nom reste vide. |
| `BookingRuleChain`, `DoctorAvailableRule`, `PatientNoOverlapRule` | Absentes : `BookAppointmentHandler` fait ces contrôles lui-même. |
| Un handler par commande et par requête | Regroupés : `AppointmentDecisionHandler`, `ConsultationHandler`, `AppointmentQueryService`, `AppointmentStatsService`. |
| `AppointmentReadRepository` | Absent : `AppointmentRepository` sert aussi aux lectures, avec `AppointmentSnapshot`. |
| `ReminderScheduler`, `NoShowScheduler` | Une seule classe, `AppointmentScheduler`. |
| `AppointmentEventPublisher`, `OutboxAppointmentEventPublisher` | `DomainEventPublisher`, `EventPublisherAdapter`. |
| `ClockPort` | Absent : `Clock` injecté dans le planificateur et l'audit, `Instant.now()` dans les handlers. |
| `AuditingAppointmentRepository` (Decorator) | `ReadAuditPort`, appelé par `AppointmentQueryService` ; trace dans `appointment_read_audit`. |
| `ReasonCipher` par OpenBao Transit | AES-GCM dans le service, clé `TABIB_APPOINTMENT_REASONKEY`. |
| `AppointmentStatsProjection`, `appointment_stats_daily` | Absentes : les statistiques sont calculées à chaque lecture. |
| `WebMapper`, `PersistenceMapper` (MapStruct) | Conversions à la main : méthodes `from` des réponses, `AppointmentMapper`. |
| `JitsiVideoRoomAdapter` | `JitsiVideoAdapter` ; le port n'a que `roomUrl`. |

`IdempotencyStore` (table `idempotency_keys`) existe dans le code et manque dans cette fiche. Les délais de
`config-repo/appointment-service.yml` (annulation, fenêtre vidéo, absence) ne sont pas lus : le code
utilise des constantes de même valeur.

## Packages

Mêmes packages que le document d'architecture (§7.1) ; les DTO portent le nom de leur schéma JSON.

```
com.teleconsult.appointment
├── domain                Java pur, aucune annotation
│   ├── model        Appointment, Consultation, TimeSlot, AppointmentStatus (State),
│   │                CancellationPolicy (Strategy), NoticePeriodCancellationPolicy, ConsultationWindow
│   ├── event        AppointmentEvent (scellée) + 8 records
│   ├── exception    AppointmentErrorCode, AppointmentException
│   └── port         AppointmentRepository, AppointmentEventPublisher, DoctorAvailabilityPort,
│                    VideoRoomPort, ClockPort   (interfaces seulement)
├── application
│   ├── command      BookAppointmentCommand + Handler, ConfirmAppointmentHandler, RejectAppointmentHandler,
│   │   │            CancelAppointmentHandler, StartConsultationHandler, EndConsultationHandler, MarkNoShowHandler
│   │   └── booking  BookingRule, BookingRuleChain, DoctorAvailableRule, PatientNoOverlapRule
│   ├── query        GetMyAppointmentsQuery + Handler, GetAppointmentQuery + Handler, GetBookedSlotsQuery + Handler,
│   │                GetStatsQuery + Handler, AppointmentReadRepository (port de lecture)
│   └── scheduler    ReminderScheduler, NoShowScheduler
└── infrastructure
    ├── web          AppointmentController, ConsultationController, AdminStatsController,
    │                BookAppointmentRequest, AppointmentDetail, AppointmentView, AppointmentPage, …, WebMapper
    ├── persistence  AppointmentJpaEntity, ConsultationJpaEntity, SpringData repos, JpaAppointmentRepositoryAdapter,
    │                JpaAppointmentReadAdapter, AuditingAppointmentRepository, PersistenceMapper, ReasonCipher
    ├── messaging    OutboxAppointmentEventPublisher, AppointmentEventMapper, DoctorEventsListener,
    │                AppointmentStatsProjection
    ├── doctor       DoctorScheduleProjection (consomme doctor-schedules), ProjectionDoctorAvailabilityAdapter
    ├── video        JitsiVideoRoomAdapter
    └── config       composition des handlers et des décorateurs, SystemClockAdapter
```

## Diagramme : domaine et application

```mermaid
classDiagram
  class Appointment {
    <<aggregate>>
    +book(UUID id, UUID patientId, UUID doctorId, TimeSlot slot, String reason, Instant now)$ Appointment
    +restore(...)$ Appointment
    +confirm(UUID actorId, Instant now)
    +reject(UUID actorId, String reason, Instant now)
    +cancel(UUID actorId, String reason, CancellationPolicy policy, Instant now)
    +startConsultation(UUID actorId, String roomName, ConsultationWindow window, Instant now)
    +complete(UUID actorId, Instant now)
    +markNoShow(ConsultationWindow window, Instant now)
    +markReminderDue(Instant now) boolean
    +pullEvents() List~AppointmentEvent~
  }
  class AppointmentStatus {
    <<enumeration>>
    PENDING
    CONFIRMED
    REJECTED
    CANCELLED
    IN_PROGRESS
    COMPLETED
    NO_SHOW
    +next() Set~AppointmentStatus~
    +transitionTo(AppointmentStatus target) AppointmentStatus
    +holdsSlot() boolean
  }
  class CancellationPolicy {
    <<interface>>
    +canCancel(TimeSlot slot, Instant now) boolean
  }
  class NoticePeriodCancellationPolicy {
    <<record>>
  }
  class AppointmentEvent {
    <<sealed interface>>
  }
  class AppointmentRepository {
    <<port>>
    +findById(UUID id) Optional~Appointment~
    +save(Appointment appointment)
  }
  class AppointmentEventPublisher {
    <<port>>
    +publish(List~AppointmentEvent~ events)
  }
  class DoctorAvailabilityPort {
    <<port>>
    +availability(UUID doctorId) Optional~DoctorAvailability~
  }
  class VideoRoomPort {
    <<port>>
    +createRoom(UUID appointmentId) String
    +joinUrl(String roomName) String
  }
  class ClockPort {
    <<port>>
    +now() Instant
  }
  class BookAppointmentCommand {
    <<record>>
    +UUID patientId
    +UUID doctorId
    +Instant startAt
    +String reason
  }
  class BookAppointmentHandler {
    +handle(BookAppointmentCommand command) UUID
  }
  class BookingRuleChain {
    +check(BookingContext context)
  }
  class BookingRule {
    <<interface>>
    +check(BookingContext context)
  }
  class DoctorAvailableRule
  class PatientNoOverlapRule
  class CancelAppointmentHandler {
    +handle(CancelAppointmentCommand command)
  }
  class GetMyAppointmentsHandler {
    +handle(GetMyAppointmentsQuery query) AppointmentPage
  }
  class GetAppointmentHandler {
    +handle(GetAppointmentQuery query) AppointmentDetail
  }
  class AppointmentReadRepository {
    <<port>>
  }

  Appointment --> AppointmentStatus
  Appointment ..> CancellationPolicy
  Appointment ..> AppointmentEvent : enregistre
  NoticePeriodCancellationPolicy ..|> CancellationPolicy
  BookAppointmentHandler --> BookingRuleChain
  BookAppointmentHandler --> AppointmentRepository
  BookAppointmentHandler --> AppointmentEventPublisher
  BookAppointmentHandler --> ClockPort
  BookingRuleChain --> BookingRule
  DoctorAvailableRule ..|> BookingRule
  PatientNoOverlapRule ..|> BookingRule
  DoctorAvailableRule --> DoctorAvailabilityPort
  CancelAppointmentHandler --> AppointmentRepository
  CancelAppointmentHandler --> CancellationPolicy
  GetMyAppointmentsHandler --> AppointmentReadRepository
  GetAppointmentHandler --> AppointmentReadRepository
```

## Diagramme : adaptateurs

```mermaid
classDiagram
  class AppointmentRepository {
    <<port>>
  }
  class JpaAppointmentRepositoryAdapter {
    <<adapter>>
  }
  class AuditingAppointmentRepository {
    <<decorator>>
  }
  class ReasonCipher {
    +encrypt(String reason) String
    +decrypt(String cipher) String
  }
  class AppointmentEventPublisher {
    <<port>>
  }
  class OutboxAppointmentEventPublisher {
    <<adapter>>
  }
  class AppointmentEventMapper
  class DoctorAvailabilityPort {
    <<port>>
  }
  class ProjectionDoctorAvailabilityAdapter {
    <<adapter>>
  }
  class DoctorScheduleProjection {
    +onSnapshot(EventEnvelope~DoctorScheduleSnapshot~ envelope)
    +find(UUID doctorId) Optional~DoctorAvailability~
  }
  class VideoRoomPort {
    <<port>>
  }
  class JitsiVideoRoomAdapter {
    <<adapter>>
  }
  class AppointmentController
  class WebMapper {
    <<mapstruct>>
  }

  JpaAppointmentRepositoryAdapter ..|> AppointmentRepository
  AuditingAppointmentRepository ..|> AppointmentRepository
  AuditingAppointmentRepository --> JpaAppointmentRepositoryAdapter : délègue
  JpaAppointmentRepositoryAdapter --> ReasonCipher
  OutboxAppointmentEventPublisher ..|> AppointmentEventPublisher
  OutboxAppointmentEventPublisher --> AppointmentEventMapper
  ProjectionDoctorAvailabilityAdapter ..|> DoctorAvailabilityPort
  ProjectionDoctorAvailabilityAdapter --> DoctorScheduleProjection : lit doctor_schedules_view
  JitsiVideoRoomAdapter ..|> VideoRoomPort
  AppointmentController --> WebMapper
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| State | `AppointmentStatus.transitionTo()` | Une seule table de transitions ; toute transition interdite lève `APPT_ILLEGAL_TRANSITION` |
| Chain of Responsibility | `BookingRuleChain` → `DoctorAvailableRule` → `PatientNoOverlapRule` | Chaque règle qui demande un port est une classe testable seule ; ajouter une règle ne touche pas au handler |
| Command | `BookAppointmentCommand` + `BookAppointmentHandler`, `GetMyAppointmentsQuery` + son handler… (un message = un handler) | Le contrôleur traduit le DTO en commande ou requête ; pas de Mediator (ADR-14) |
| Strategy | `CancellationPolicy` | Délai d'annulation réglable sans toucher à l'agrégat |
| Decorator | `AuditingAppointmentRepository` | L'audit des lectures du motif s'ajoute sans modifier l'adaptateur JPA (ADR-22) |
| Adapter | `JpaAppointmentRepositoryAdapter`, `OutboxAppointmentEventPublisher`, `ProjectionDoctorAvailabilityAdapter`, `JitsiVideoRoomAdapter` | Le domaine ne voit que des ports |
| Factory Method | `Appointment.book()` / `restore()` | Création avec invariants et événement, ou reconstruction sans événement |
| Observer | Événements via outbox ; `AppointmentStatsProjection` met à jour `appointment_stats_daily` | Les autres services réagissent sans être appelés |

## Flux de réservation

1. `AppointmentController` reçoit `BookAppointmentRequest` + `Idempotency-Key`, construit `BookAppointmentCommand` avec `patientId` = `CurrentUser.id` (jamais le corps).
2. `BookAppointmentHandler` : `BookingRuleChain.check()` (projection locale : vérifié, plage, absence, alignement ; pas de chevauchement patient).
3. `Appointment.book()` → `AppointmentRepository.save()` → `AppointmentEventPublisher.publish(pullEvents())`, dans **une** transaction.
4. L'index unique partiel `uq_doctor_slot_active` tranche la course entre deux patients : l'adaptateur JPA traduit la violation en `AppointmentException(SLOT_TAKEN)` → 409 `APPT_SLOT_TAKEN`.
5. `DoctorScheduleProjection` ignore tout instantané dont la `version` n'est pas plus récente que celle déjà connue (ADR-28).

## Règles

- `domain.port` ne contient que des interfaces (A = 1, test de stabilité).
- `application` ne dépend jamais d'`infrastructure` ; `AppointmentReadRepository` est un port de lecture qui renvoie des vues (records), jamais l'agrégat.
- Le motif est chiffré par `ReasonCipher` (OpenBao Transit), rendu seulement par `GetAppointmentHandler` et audité par `AuditingAppointmentRepository`.
- Une seule classe d'exception, `AppointmentException`, avec un `AppointmentErrorCode` par cas : les codes sont ceux de `contracts/errors/appointment-errors.json` (test `ContractConformityTest`).
