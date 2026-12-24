package com.teleconsult.appointment.domain.model;

import com.teleconsult.appointment.domain.event.AppointmentCancelled;
import com.teleconsult.appointment.domain.event.AppointmentConfirmed;
import com.teleconsult.appointment.domain.event.AppointmentCreated;
import com.teleconsult.appointment.domain.event.AppointmentEvent;
import com.teleconsult.appointment.domain.event.AppointmentNoShow;
import com.teleconsult.appointment.domain.event.AppointmentRejected;
import com.teleconsult.appointment.domain.event.AppointmentReminderDue;
import com.teleconsult.appointment.domain.event.ConsultationCompleted;
import com.teleconsult.appointment.domain.event.ConsultationStarted;
import com.teleconsult.appointment.domain.exception.AppointmentErrorCode;
import com.teleconsult.appointment.domain.exception.AppointmentException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Agrégat rendez-vous (doc §7.2, §14.4). Chaque méthode métier vérifie l'acteur, applique la
 * transition via {@link AppointmentStatus#transitionTo} et enregistre un événement que le handler
 * récupère avec {@link #pullEvents()}. Le temps est toujours passé en paramètre (ClockPort).
 */
public final class Appointment {

  public static final int MAX_REASON_LENGTH = 500;
  public static final int MAX_CANCEL_REASON_LENGTH = 300;

  private final UUID id;
  private final UUID patientId;
  private final UUID doctorId;
  private final TimeSlot slot;
  private final String reason;
  private AppointmentStatus status;
  private String cancelReason;
  private Instant reminderSentAt;
  private Consultation consultation;
  private final List<AppointmentEvent> pendingEvents = new ArrayList<>();

  private Appointment(
      UUID id,
      UUID patientId,
      UUID doctorId,
      TimeSlot slot,
      String reason,
      AppointmentStatus status,
      String cancelReason,
      Instant reminderSentAt,
      Consultation consultation) {
    this.id = Objects.requireNonNull(id, "id");
    this.patientId = Objects.requireNonNull(patientId, "patientId");
    this.doctorId = Objects.requireNonNull(doctorId, "doctorId");
    this.slot = Objects.requireNonNull(slot, "slot");
    this.reason = normalize(reason, MAX_REASON_LENGTH, "reason");
    this.status = Objects.requireNonNull(status, "status");
    this.cancelReason = cancelReason;
    this.reminderSentAt = reminderSentAt;
    this.consultation = consultation;
  }

  /** Crée un rendez-vous PENDING. Les règles qui demandent un port sont vérifiées avant. */
  public static Appointment book(
      UUID id, UUID patientId, UUID doctorId, TimeSlot slot, String reason, Instant now) {
    if (patientId != null && patientId.equals(doctorId)) {
      throw new IllegalArgumentException("Un médecin ne peut pas réserver chez lui-même");
    }
    if (slot != null && !slot.startsAfter(now)) {
      throw new AppointmentException(
          AppointmentErrorCode.SLOT_IN_PAST, "Le créneau doit être dans le futur.");
    }
    Appointment appointment =
        new Appointment(
            id, patientId, doctorId, slot, reason, AppointmentStatus.PENDING, null, null, null);
    appointment.pendingEvents.add(
        new AppointmentCreated(id, patientId, doctorId, slot.startAt(), now));
    return appointment;
  }

  /** Reconstruit un rendez-vous lu en base, sans événement. */
  public static Appointment restore(
      UUID id,
      UUID patientId,
      UUID doctorId,
      TimeSlot slot,
      String reason,
      AppointmentStatus status,
      String cancelReason,
      Instant reminderSentAt,
      Consultation consultation) {
    return new Appointment(
        id, patientId, doctorId, slot, reason, status, cancelReason, reminderSentAt, consultation);
  }

  /** Le médecin du rendez-vous confirme une demande PENDING. */
  public void confirm(UUID actorId, Instant now) {
    requireDoctor(actorId);
    status = status.transitionTo(AppointmentStatus.CONFIRMED);
    pendingEvents.add(new AppointmentConfirmed(id, patientId, doctorId, slot.startAt(), now));
  }

  /** Le médecin du rendez-vous refuse une demande PENDING, motif obligatoire. */
  public void reject(UUID actorId, String rejectReason, Instant now) {
    requireDoctor(actorId);
    if (rejectReason == null || rejectReason.isBlank()) {
      throw new AppointmentException(
          AppointmentErrorCode.REJECTION_REASON_REQUIRED, "Le motif du refus est obligatoire.");
    }
    status = status.transitionTo(AppointmentStatus.REJECTED);
    cancelReason = normalize(rejectReason, MAX_CANCEL_REASON_LENGTH, "rejectReason");
    pendingEvents.add(new AppointmentRejected(id, patientId, doctorId, slot.startAt(), now));
  }

  /** Le patient ou le médecin annule. Un rendez-vous confirmé suit la politique d'annulation. */
  public void cancel(UUID actorId, String reasonText, CancellationPolicy policy, Instant now) {
    if (!isParticipant(actorId)) {
      throw forbidden();
    }
    if (status == AppointmentStatus.CONFIRMED && !policy.canCancel(slot, now)) {
      throw new AppointmentException(
          AppointmentErrorCode.CANCELLATION_TOO_LATE, "Le délai d'annulation est dépassé.");
    }
    status = status.transitionTo(AppointmentStatus.CANCELLED);
    cancelReason = normalize(reasonText, MAX_CANCEL_REASON_LENGTH, "cancelReason");
    pendingEvents.add(new AppointmentCancelled(id, patientId, doctorId, slot.startAt(), now));
  }

  /** Le médecin démarre la téléconsultation dans la fenêtre autorisée. */
  public void startConsultation(
      UUID actorId, String roomName, ConsultationWindow window, Instant now) {
    requireDoctor(actorId);
    AppointmentStatus target = status.transitionTo(AppointmentStatus.IN_PROGRESS);
    if (!window.isOpen(slot, now)) {
      throw outsideWindow();
    }
    consultation = new Consultation(roomName, now, null);
    status = target;
    pendingEvents.add(new ConsultationStarted(id, patientId, doctorId, slot.startAt(), now));
  }

  /** Le médecin termine la téléconsultation. */
  public void complete(UUID actorId, Instant now) {
    requireDoctor(actorId);
    status = status.transitionTo(AppointmentStatus.COMPLETED);
    consultation.end(now);
    pendingEvents.add(new ConsultationCompleted(id, patientId, doctorId, slot.startAt(), now));
  }

  /** NoShowScheduler : rendez-vous confirmé jamais démarré, fenêtre fermée. */
  public void markNoShow(ConsultationWindow window, Instant now) {
    AppointmentStatus target = status.transitionTo(AppointmentStatus.NO_SHOW);
    if (!now.isAfter(window.closesAt(slot))) {
      throw outsideWindow();
    }
    status = target;
    pendingEvents.add(new AppointmentNoShow(id, patientId, doctorId, slot.startAt(), now));
  }

  /**
   * ReminderScheduler : enregistre le rappel d'un rendez-vous confirmé, une seule fois.
   *
   * @return faux si le rappel était déjà envoyé ou si le rendez-vous n'est plus confirmé
   */
  public boolean markReminderDue(Instant now) {
    if (status != AppointmentStatus.CONFIRMED || reminderSentAt != null) {
      return false;
    }
    reminderSentAt = now;
    pendingEvents.add(new AppointmentReminderDue(id, patientId, doctorId, slot.startAt(), now));
    return true;
  }

  /** Renvoie les événements enregistrés depuis le dernier appel, puis les oublie. */
  public List<AppointmentEvent> pullEvents() {
    List<AppointmentEvent> events = List.copyOf(pendingEvents);
    pendingEvents.clear();
    return events;
  }

  public boolean isParticipant(UUID userId) {
    return patientId.equals(userId) || doctorId.equals(userId);
  }

  private void requireDoctor(UUID actorId) {
    if (!doctorId.equals(actorId)) {
      throw forbidden();
    }
  }

  private static AppointmentException forbidden() {
    return new AppointmentException(
        AppointmentErrorCode.FORBIDDEN, "Action réservée à un participant autorisé.");
  }

  private static AppointmentException outsideWindow() {
    return new AppointmentException(
        AppointmentErrorCode.OUTSIDE_CONSULTATION_WINDOW,
        "La téléconsultation n'est pas ouverte à cette heure.");
  }

  /** Vrai si cette demande est celle qui a créé ce rendez-vous (rejeu d'une Idempotency-Key). */
  public boolean isSameBooking(UUID otherDoctorId, Instant startAt, String otherReason) {
    return doctorId.equals(otherDoctorId)
        && slot.startAt().equals(startAt)
        && Objects.equals(reason, normalize(otherReason, MAX_REASON_LENGTH, "reason"));
  }

  private static String normalize(String text, int maxLength, String field) {
    if (text == null || text.isBlank()) {
      return null;
    }
    String trimmed = text.strip();
    if (trimmed.length() > maxLength) {
      throw new IllegalArgumentException(field + " dépasse " + maxLength + " caractères");
    }
    return trimmed;
  }

  public UUID id() {
    return id;
  }

  public UUID patientId() {
    return patientId;
  }

  public UUID doctorId() {
    return doctorId;
  }

  public TimeSlot slot() {
    return slot;
  }

  /** Donnée de santé : à chiffrer au repos, jamais dans un log ni un événement. */
  public Optional<String> reason() {
    return Optional.ofNullable(reason);
  }

  public AppointmentStatus status() {
    return status;
  }

  public Optional<String> cancelReason() {
    return Optional.ofNullable(cancelReason);
  }

  public Optional<Instant> reminderSentAt() {
    return Optional.ofNullable(reminderSentAt);
  }

  public Optional<Consultation> consultation() {
    return Optional.ofNullable(consultation);
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Appointment that && id.equals(that.id);
  }

  @Override
  public int hashCode() {
    return id.hashCode();
  }

  /** Sans motif : le toString peut finir dans un log. */
  @Override
  public String toString() {
    return "Appointment[id=" + id + ", status=" + status + ", startAt=" + slot.startAt() + "]";
  }
}
