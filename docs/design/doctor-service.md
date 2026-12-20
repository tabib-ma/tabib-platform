# doctor-service

Catalogue des médecins, spécialités, horaires et absences. Style **en couches** + **CQRS niveau 1** :
les écritures passent par des services transactionnels, la recherche lit une projection plate.
Contrats : `contracts/openapi/doctor-service.yaml`, `contracts/http/doctor/`, `contracts/events/doctor-event.schema.json`,
`contracts/events/doctor-schedule-snapshot.schema.json`, `contracts/errors/doctor-errors.json`.

## Packages

```
com.teleconsult.doctor
├── profile    web: DoctorController, MyProfileController, DoctorAdminController
│              service: DoctorProfileService, DoctorVerificationService, DoctorSearchService
│              repository: DoctorRepository, DoctorSearchRepository · model: Doctor, VerificationStatus
├── schedule   web: MyScheduleController, SlotController
│              service: ScheduleService, SlotGenerator, ScheduleSnapshotPublisher
│              repository: WeeklySlotRepository, AbsenceRepository · model: WeeklySlot, Absence, Schedule
├── specialty  web: SpecialtyController, SpecialtyAdminController · service: SpecialtyService
│              repository: SpecialtyRepository · model: Specialty
├── events     DoctorEventMapper, UserRegisteredConsumer, UserStatusChangedConsumer
└── shared     DoctorErrorCode, DoctorException
```

## Diagramme de classes

```mermaid
classDiagram
  class Doctor {
    <<entity>>
    +UUID id
    +UUID userId
    +String displayName
    +String bio
    +String licenseNumber
    +ConsultationMode consultationMode
    +Set~Specialty~ specialties
    +VerificationStatus status
    +long version
    +updateProfile(UpdateProfileRequest request)
    +verify()
    +reject(String comment)
    +deactivate()
  }
  class VerificationStatus {
    <<enumeration>>
    PENDING_REVIEW
    VERIFIED
    REJECTED
    DEACTIVATED
    +canMoveTo(VerificationStatus target) boolean
  }
  class Schedule {
    <<aggregate>>
    +UUID doctorId
    +ZoneId timezone
    +int slotDurationMinutes
    +List~WeeklySlot~ weeklySlots
    +List~Absence~ absences
    +replaceWeek(List~WeeklySlot~ slots)
    +addAbsence(Absence absence)
  }
  class WeeklySlot {
    <<record>>
    +DayOfWeek day
    +LocalTime start
    +LocalTime end
    +overlaps(WeeklySlot other) boolean
  }
  class Absence {
    <<entity>>
    +UUID id
    +Instant from
    +Instant to
    +String reason
  }
  class Specialty {
    <<entity>>
    +String code
    +String name
    +boolean active
  }
  class DoctorProfileService {
    +updateMyProfile(UUID userId, UpdateProfileRequest request) DoctorMe
    +createPendingProfile(UUID userId, String displayName)
  }
  class DoctorVerificationService {
    +decide(UUID doctorId, VerificationRequest request) DoctorMe
  }
  class DoctorSearchService {
    +search(String specialty, Pageable page) DoctorPage
    +publicProfile(UUID id) DoctorProfile
  }
  class ScheduleService {
    +replace(UUID userId, ScheduleRequest request) Schedule
    +addAbsence(UUID userId, AbsenceRequest request) Absence
    +removeAbsence(UUID userId, UUID absenceId)
  }
  class SlotGenerator {
    +generate(Schedule schedule, Instant from, Instant to) AvailableSlots
  }
  class ScheduleSnapshotPublisher {
    +publish(Doctor doctor, Schedule schedule)
  }
  class DoctorScheduleSnapshot {
    <<record>>
    +UUID doctorId
    +long version
    +boolean verified
    +int slotDurationMinutes
    +String timezone
    +List weeklySlots
    +List absences
  }
  class DoctorScheduleSnapshotBuilder {
    +from(Doctor doctor) DoctorScheduleSnapshotBuilder
    +schedule(Schedule schedule) DoctorScheduleSnapshotBuilder
    +build() DoctorScheduleSnapshot
  }
  class UserRegisteredConsumer
  class IdempotentEventHandler~T~ {
    <<abstract>>
  }
  class OutboxEventPublisher

  Doctor --> VerificationStatus
  Doctor --> Specialty
  Schedule --> WeeklySlot
  Schedule --> Absence
  DoctorVerificationService --> Doctor
  DoctorVerificationService --> ScheduleSnapshotPublisher : verified change
  ScheduleService --> Schedule
  ScheduleService --> ScheduleSnapshotPublisher
  SlotGenerator --> Schedule
  ScheduleSnapshotPublisher --> DoctorScheduleSnapshotBuilder
  DoctorScheduleSnapshotBuilder --> DoctorScheduleSnapshot
  ScheduleSnapshotPublisher --> OutboxEventPublisher : doctor-schedules
  DoctorProfileService --> OutboxEventPublisher : DOCTOR_PROFILE_UPDATED
  UserRegisteredConsumer --|> IdempotentEventHandler
  UserRegisteredConsumer --> DoctorProfileService
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Builder | `DoctorScheduleSnapshotBuilder` | L'instantané assemble fiche + horaire + absences ; un seul constructeur lisible, version reprise de `Doctor.version` |
| State (léger) | `VerificationStatus.canMoveTo()` | PENDING_REVIEW → VERIFIED ou REJECTED ; REJECTED → PENDING_REVIEW après correction ; DEACTIVATED est final |
| Observer (outbox) | `ScheduleSnapshotPublisher` | Toute modification d'horaire, d'absence ou de vérification republie l'instantané complet (ADR-28) |
| Template Method | `UserRegisteredConsumer`, `UserStatusChangedConsumer` | Consommateurs idempotents du starter |
| Strategy | `SlotGenerator` (pur, sans état) | Créneaux = plages hebdomadaires découpées par la durée, moins les absences ; testable sans base |
| CQRS niveau 1 | `DoctorSearchService` lit `doctor_search_view` | Recherche par spécialité sans jointures ; la vue est mise à jour dans la même transaction que l'écriture |

## Règles

- Un seul publieur d'instantané : `ScheduleSnapshotPublisher`. Il est appelé après **toute** écriture qui change ce que appointment doit savoir (horaire, absence, vérification, désactivation).
- `Absence.reason` ne quitte jamais le service : absent de l'instantané et de l'événement (contre-exemple `absence-avec-motif`).
- Les endpoints publics ne montrent que les médecins VERIFIED ; `DoctorProfile` n'a pas de `licenseNumber`.
- Conflit `@Version` → `DOC_VERSION_CONFLICT` (409), jamais un retry silencieux.
