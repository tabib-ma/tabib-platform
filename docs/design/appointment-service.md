# appointment-service

Cœur métier : réservation, cycle de vie, téléconsultation. Style **hexagonal** (ADR-03), **CQRS niveau 1**
et **projection locale des horaires** (ADR-28) : aucun appel synchrone vers doctor-service pour réserver.
Contrats : `contracts/openapi/appointment-service.yaml`, `contracts/http/appointment/`,
`contracts/events/appointment-event.schema.json`, `contracts/errors/appointment-errors.json`.

## Packages

```
com.teleconsult.appointment
├── domain
│   ├── model        Appointment, AppointmentStatus, TimeSlot, Consultation, CancellationPolicy,
│   │                NoticePeriodCancellationPolicy, ConsultationWindow
│   ├── event        AppointmentEvent (scellée) + 8 records
│   ├── exception    AppointmentErrorCode, AppointmentException
│   └── port         AppointmentRepository, AppointmentEventPublisher, DoctorAvailabilityPort,
│                    VideoRoomPort, ClockPort
├── application
│   ├── command      BookAppointmentCommand/Handler, ConfirmAppointmentHandler, RejectAppointmentHandler,
│   │                CancelAppointmentHandler, StartConsultationHandler, EndConsultationHandler
│   │   └── booking  BookingRule, BookingRuleChain, DoctorAvailableRule, PatientNoOverlapRule
│   ├── query        AppointmentQueryHandler, AppointmentReadRepository (port de lecture), vues
│   └── scheduler    ReminderScheduler, NoShowScheduler
└── infrastructure
    ├── web          AppointmentController, ConsultationController, AdminStatsController, DTO records, WebMapper
    ├── persistence  AppointmentJpaEntity, SpringDataAppointmentRepository, JpaAppointmentAdapter,
    │                JpaAppointmentReadAdapter, AuditingAppointmentRepository, ReasonCipher
    ├── messaging    OutboxAppointmentEventPublisher, AppointmentEventMapper, DoctorEventsConsumer,
    │                StatsProjectionConsumer
    ├── doctor       DoctorScheduleProjection, DoctorSchedulesConsumer, ProjectionDoctorAvailabilityAdapter
    ├── video        JitsiVideoRoomAdapter
    └── config       BeanConfig (composition des handlers et décorateurs), SystemClockAdapter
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
  class AppointmentQueryHandler {
    +mine(UUID userId, AppointmentStatus status, int page, int size) AppointmentPage
    +detail(UUID id, CurrentUser user) AppointmentDetail
    +bookedSlots(UUID doctorId, Instant from, Instant to) BookedSlots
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
  AppointmentQueryHandler --> AppointmentReadRepository
```

## Diagramme : adaptateurs

```mermaid
classDiagram
  class AppointmentRepository {
    <<port>>
  }
  class JpaAppointmentAdapter {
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
    +apply(DoctorScheduleSnapshot snapshot) boolean
  }
  class DoctorSchedulesConsumer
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

  JpaAppointmentAdapter ..|> AppointmentRepository
  AuditingAppointmentRepository ..|> AppointmentRepository
  AuditingAppointmentRepository --> JpaAppointmentAdapter : délègue
  JpaAppointmentAdapter --> ReasonCipher
  OutboxAppointmentEventPublisher ..|> AppointmentEventPublisher
  OutboxAppointmentEventPublisher --> AppointmentEventMapper
  ProjectionDoctorAvailabilityAdapter ..|> DoctorAvailabilityPort
  ProjectionDoctorAvailabilityAdapter --> DoctorScheduleProjection
  DoctorSchedulesConsumer --> DoctorScheduleProjection : version plus récente seulement
  JitsiVideoRoomAdapter ..|> VideoRoomPort
  AppointmentController --> WebMapper
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| State | `AppointmentStatus.transitionTo()` | Une seule table de transitions ; toute transition interdite lève `APPT_ILLEGAL_TRANSITION` |
| Chain of Responsibility | `BookingRuleChain` → `DoctorAvailableRule` → `PatientNoOverlapRule` | Chaque règle qui demande un port est une classe testable seule ; ajouter une règle ne touche pas au handler |
| Command | `BookAppointmentCommand` + `BookAppointmentHandler` (une commande = un handler) | Le contrôleur traduit le DTO en commande ; pas de Mediator (ADR-14) |
| Strategy | `CancellationPolicy` | Délai d'annulation réglable sans toucher à l'agrégat |
| Decorator | `AuditingAppointmentRepository` | L'audit des lectures du motif s'ajoute sans modifier l'adaptateur JPA (ADR-22) |
| Adapter | `JpaAppointmentAdapter`, `OutboxAppointmentEventPublisher`, `ProjectionDoctorAvailabilityAdapter`, `JitsiVideoRoomAdapter` | Le domaine ne voit que des ports |
| Factory Method | `Appointment.book()` / `restore()` | Création avec invariants et événement, ou reconstruction sans événement |
| Observer | Événements via outbox ; `StatsProjectionConsumer` met à jour `appointment_stats_daily` | Les autres services réagissent sans être appelés |

## Flux de réservation

1. `AppointmentController` reçoit `BookAppointmentRequest` + `Idempotency-Key`, construit `BookAppointmentCommand` avec `patientId` = `CurrentUser.id` (jamais le corps).
2. `BookAppointmentHandler` : `BookingRuleChain.check()` (projection locale : vérifié, plage, absence, alignement ; pas de chevauchement patient).
3. `Appointment.book()` → `AppointmentRepository.save()` → `AppointmentEventPublisher.publish(pullEvents())`, dans **une** transaction.
4. L'index unique partiel `uq_doctor_slot_active` tranche la course entre deux patients → `APPT_SLOT_TAKEN`.

## Règles

- `domain.port` ne contient que des interfaces (A = 1, test de stabilité).
- `application` ne dépend jamais d'`infrastructure` ; `AppointmentReadRepository` est un port de lecture qui renvoie des vues (records), jamais l'agrégat.
- Le motif est chiffré par `ReasonCipher` (OpenBao Transit), lu seulement par `detail()` et audité.
