# doctor-service

Catalogue des médecins, spécialités, horaires et absences. Style **en couches** + **CQRS niveau 1** :
les écritures passent par des services transactionnels, la recherche lit une projection plate.
Contrats : `contracts/openapi/doctor-service.yaml`, `contracts/http/doctor/`, `contracts/events/doctor-event.schema.json`,
`contracts/events/doctor-schedule-snapshot.schema.json`, `contracts/errors/doctor-errors.json`.

## Packages

Mêmes packages que le document d'architecture (§6.1) ; les DTO portent le nom de leur schéma JSON.

```
com.teleconsult.doctor
├── profile/
│   ├── web/         DoctorController, MyProfileController, AdminDoctorController, UpdateProfileRequest, DoctorMe, VerificationRequest
│   ├── command/     UpdateProfileHandler, VerifyDoctorHandler
│   ├── query/       SearchDoctorsHandler, DoctorReadRepository, DoctorCard, DoctorProfile, DoctorPage
│   ├── repository/  DoctorRepository
│   └── model/       Doctor, VerificationStatus
├── specialty/
│   ├── web/         SpecialtyController, SpecialtyAdminController, Specialty, SpecialtyRequest
│   ├── service/     SpecialtyService
│   ├── repository/  SpecialtyRepository
│   └── model/       SpecialtyEntity
├── schedule/
│   ├── web/         ScheduleController, SlotsController, ScheduleRequest, Schedule, AbsenceRequest, Absence, AvailableSlots
│   ├── service/     ScheduleService, SlotCalculator, ScheduleSnapshotPublisher, DoctorScheduleSnapshotBuilder
│   ├── repository/  WeeklySlotRepository, AbsenceRepository
│   └── model/       WeeklySchedule, WeeklySlot, AbsenceEntity, Slot (record)
├── events/          UserEventsListener, DoctorEventMapper
├── shared/          DoctorErrorCode, DoctorException
└── config/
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
    +Set~SpecialtyEntity~ specialties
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
  class WeeklySchedule {
    <<aggregate>>
    +UUID doctorId
    +ZoneId timezone
    +int slotDurationMinutes
    +List~WeeklySlot~ weeklySlots
    +List~AbsenceEntity~ absences
    +replaceWeek(List~WeeklySlot~ slots)
    +addAbsence(AbsenceEntity absence)
  }
  class WeeklySlot {
    <<record>>
    +DayOfWeek day
    +LocalTime start
    +LocalTime end
    +overlaps(WeeklySlot other) boolean
  }
  class AbsenceEntity {
    <<entity>>
    +UUID id
    +Instant from
    +Instant to
    +String reason
  }
  class SpecialtyEntity {
    <<entity>>
    +String code
    +String name
    +boolean active
  }
  class UpdateProfileHandler {
    +handle(UUID userId, UpdateProfileRequest request) DoctorMe
    +createPending(UUID userId, String displayName)
  }
  class VerifyDoctorHandler {
    +handle(UUID doctorId, VerificationRequest request) DoctorMe
  }
  class SearchDoctorsHandler {
    +search(String specialty, Pageable page) DoctorPage
    +publicProfile(UUID id) DoctorProfile
  }
  class DoctorReadRepository {
    +findCards(String specialty, Pageable page) Page~DoctorCard~
  }
  class ScheduleService {
    +replace(UUID userId, ScheduleRequest request) Schedule
    +addAbsence(UUID userId, AbsenceRequest request) Absence
    +removeAbsence(UUID userId, UUID absenceId)
  }
  class SlotCalculator {
    +calculate(WeeklySchedule schedule, Instant from, Instant to) AvailableSlots
  }
  class ScheduleSnapshotPublisher {
    +publish(Doctor doctor, WeeklySchedule schedule)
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
    +schedule(WeeklySchedule schedule) DoctorScheduleSnapshotBuilder
    +build() DoctorScheduleSnapshot
  }
  class UserEventsListener
  class IdempotentEventHandler~T~ {
    <<abstract>>
  }
  class OutboxEventPublisher

  Doctor --> VerificationStatus
  Doctor --> SpecialtyEntity
  WeeklySchedule --> WeeklySlot
  WeeklySchedule --> AbsenceEntity
  VerifyDoctorHandler --> Doctor
  VerifyDoctorHandler --> ScheduleSnapshotPublisher : changement de vérification
  SearchDoctorsHandler --> DoctorReadRepository
  ScheduleService --> WeeklySchedule
  ScheduleService --> ScheduleSnapshotPublisher
  SlotCalculator --> WeeklySchedule
  ScheduleSnapshotPublisher --> DoctorScheduleSnapshotBuilder
  DoctorScheduleSnapshotBuilder --> DoctorScheduleSnapshot
  ScheduleSnapshotPublisher --> OutboxEventPublisher : doctor-schedules
  UpdateProfileHandler --> OutboxEventPublisher : DOCTOR_PROFILE_UPDATED
  UserEventsListener --|> IdempotentEventHandler
  UserEventsListener --> UpdateProfileHandler : profil PENDING_REVIEW
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Builder | `DoctorScheduleSnapshotBuilder` | L'instantané assemble fiche + horaire + absences ; un seul constructeur lisible, version reprise de `Doctor.version` |
| State (léger) | `VerificationStatus.canMoveTo()` | PENDING_REVIEW → VERIFIED ou REJECTED ; REJECTED → PENDING_REVIEW après correction ; DEACTIVATED est final |
| Observer (outbox) | `ScheduleSnapshotPublisher` | Toute modification d'horaire, d'absence ou de vérification republie l'instantané complet (ADR-28) |
| Template Method | `UserEventsListener` | Consommateur idempotent du starter (USER_REGISTERED, USER_STATUS_CHANGED) |
| Strategy | `SlotCalculator` (pur, sans état) | Créneaux = plages hebdomadaires découpées par la durée, moins les absences ; testable sans base |
| CQRS niveau 1 | `UpdateProfileHandler`, `VerifyDoctorHandler` écrivent ; `SearchDoctorsHandler` lit via `DoctorReadRepository` (projections Spring Data → `DoctorCard`) | Lecture sans passer par l'entité ; cache L1/L2 comme au §6.4 du document |

## Règles

- Quand un DTO et une entité JPA auraient le même nom (`Specialty`, `Absence`), l'entité prend le suffixe `Entity` ; le DTO garde le nom du schéma JSON.

- Un seul publieur d'instantané : `ScheduleSnapshotPublisher`. Il est appelé après **toute** écriture qui change ce que appointment doit savoir (horaire, absence, vérification, désactivation).
- `Absence.reason` ne quitte jamais le service : absent de l'instantané et de l'événement (contre-exemple `absence-avec-motif`).
- Les endpoints publics ne montrent que les médecins VERIFIED ; `DoctorProfile` n'a pas de `licenseNumber`.
- Conflit `@Version` → `DOC_VERSION_CONFLICT` (409), jamais un retry silencieux.
