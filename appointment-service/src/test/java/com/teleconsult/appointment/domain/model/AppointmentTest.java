package com.teleconsult.appointment.domain.model;

import static com.teleconsult.appointment.domain.model.AppointmentFixtures.BOOKED_AT;
import static com.teleconsult.appointment.domain.model.AppointmentFixtures.DOCTOR;
import static com.teleconsult.appointment.domain.model.AppointmentFixtures.ID;
import static com.teleconsult.appointment.domain.model.AppointmentFixtures.OTHER;
import static com.teleconsult.appointment.domain.model.AppointmentFixtures.PATIENT;
import static com.teleconsult.appointment.domain.model.AppointmentFixtures.REASON;
import static com.teleconsult.appointment.domain.model.AppointmentFixtures.SLOT;
import static com.teleconsult.appointment.domain.model.AppointmentFixtures.START;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critères d'acceptation du cycle de vie (doc §7.2). */
class AppointmentTest {

  private static final ConsultationWindow WINDOW = ConsultationWindow.standard();
  private static final CancellationPolicy POLICY = NoticePeriodCancellationPolicy.twoHoursBefore();

  private static void assertError(Runnable action, AppointmentErrorCode code) {
    assertThatThrownBy(action::run)
        .isInstanceOf(AppointmentException.class)
        .extracting(e -> ((AppointmentException) e).errorCode())
        .isEqualTo(code);
  }

  @Nested
  class Reservation {

    @Test
    void creeUnRendezVousEnAttenteEtUnEvenement() {
      Appointment appointment = Appointment.book(ID, PATIENT, DOCTOR, SLOT, REASON, BOOKED_AT);

      assertThat(appointment.status()).isEqualTo(AppointmentStatus.PENDING);
      assertThat(appointment.reason()).contains(REASON);
      assertThat(appointment.pullEvents())
          .containsExactly(new AppointmentCreated(ID, PATIENT, DOCTOR, START, BOOKED_AT));
    }

    @Test
    void refuseUnCreneauPasse() {
      assertError(
          () -> Appointment.book(ID, PATIENT, DOCTOR, SLOT, null, START),
          AppointmentErrorCode.SLOT_IN_PAST);
    }

    @Test
    void refuseQuUnMedecinReserveChezLuiMeme() {
      assertThatThrownBy(() -> Appointment.book(ID, DOCTOR, DOCTOR, SLOT, null, BOOKED_AT))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nettoieLeMotifEtAccepteSonAbsence() {
      assertThat(Appointment.book(ID, PATIENT, DOCTOR, SLOT, "  toux  ", BOOKED_AT).reason())
          .contains("toux");
      assertThat(Appointment.book(ID, PATIENT, DOCTOR, SLOT, "   ", BOOKED_AT).reason()).isEmpty();
    }

    @Test
    void refuseUnMotifTropLong() {
      String tooLong = "x".repeat(Appointment.MAX_REASON_LENGTH + 1);
      assertThatThrownBy(() -> Appointment.book(ID, PATIENT, DOCTOR, SLOT, tooLong, BOOKED_AT))
          .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void leToStringNeContientPasLeMotif() {
      assertThat(AppointmentFixtures.pending().toString()).doesNotContain(REASON);
    }
  }

  @Nested
  class Confirmation {

    @Test
    void leMedecinConfirme() {
      Appointment appointment = AppointmentFixtures.pending();
      appointment.confirm(DOCTOR, BOOKED_AT);

      assertThat(appointment.status()).isEqualTo(AppointmentStatus.CONFIRMED);
      assertThat(appointment.pullEvents()).singleElement().isInstanceOf(AppointmentConfirmed.class);
    }

    @Test
    void lePatientNePeutPasConfirmer() {
      assertError(
          () -> AppointmentFixtures.pending().confirm(PATIENT, BOOKED_AT),
          AppointmentErrorCode.FORBIDDEN);
    }

    @Test
    void onNeConfirmePasDeuxFois() {
      assertError(
          () -> AppointmentFixtures.confirmed().confirm(DOCTOR, BOOKED_AT),
          AppointmentErrorCode.ILLEGAL_TRANSITION);
    }
  }

  @Nested
  class Refus {

    @Test
    void leMedecinRefuseAvecUnMotif() {
      Appointment appointment = AppointmentFixtures.pending();
      appointment.reject(DOCTOR, " Hors de ma spécialité ", BOOKED_AT);

      assertThat(appointment.status()).isEqualTo(AppointmentStatus.REJECTED);
      assertThat(appointment.cancelReason()).contains("Hors de ma spécialité");
      assertThat(appointment.pullEvents()).singleElement().isInstanceOf(AppointmentRejected.class);
    }

    @Test
    void leMotifDuRefusEstObligatoire() {
      assertError(
          () -> AppointmentFixtures.pending().reject(DOCTOR, " ", BOOKED_AT),
          AppointmentErrorCode.REJECTION_REASON_REQUIRED);
      assertError(
          () -> AppointmentFixtures.pending().reject(DOCTOR, null, BOOKED_AT),
          AppointmentErrorCode.REJECTION_REASON_REQUIRED);
    }

    @Test
    void unAutreMedecinNePeutPasRefuser() {
      assertError(
          () -> AppointmentFixtures.pending().reject(OTHER, "non", BOOKED_AT),
          AppointmentErrorCode.FORBIDDEN);
    }

    @Test
    void onNeRefusePasUnRendezVousConfirme() {
      assertError(
          () -> AppointmentFixtures.confirmed().reject(DOCTOR, "non", BOOKED_AT),
          AppointmentErrorCode.ILLEGAL_TRANSITION);
    }
  }

  @Nested
  class Annulation {

    @Test
    void lePatientAnnuleUneDemandeEnAttenteAToutMoment() {
      Appointment appointment = AppointmentFixtures.pending();
      appointment.cancel(PATIENT, "Empêchement", POLICY, START.minusSeconds(60));

      assertThat(appointment.status()).isEqualTo(AppointmentStatus.CANCELLED);
      assertThat(appointment.cancelReason()).contains("Empêchement");
      assertThat(appointment.pullEvents()).singleElement().isInstanceOf(AppointmentCancelled.class);
    }

    @Test
    void leMedecinAnnuleUnRendezVousConfirmeAvantLeDelai() {
      Appointment appointment = AppointmentFixtures.confirmed();
      appointment.cancel(DOCTOR, null, POLICY, START.minus(Duration.ofHours(2)));

      assertThat(appointment.status()).isEqualTo(AppointmentStatus.CANCELLED);
      assertThat(appointment.cancelReason()).isEmpty();
    }

    @Test
    void refuseLAnnulationDUnConfirmeApresLeDelai() {
      Instant tooLate = START.minus(Duration.ofHours(2)).plusSeconds(1);
      assertError(
          () -> AppointmentFixtures.confirmed().cancel(PATIENT, null, POLICY, tooLate),
          AppointmentErrorCode.CANCELLATION_TOO_LATE);
    }

    @Test
    void unTiersNePeutPasAnnuler() {
      assertError(
          () -> AppointmentFixtures.pending().cancel(OTHER, null, POLICY, BOOKED_AT),
          AppointmentErrorCode.FORBIDDEN);
    }

    @Test
    void onNAnnulePasUneConsultationEnCours() {
      assertError(
          () -> AppointmentFixtures.inProgress().cancel(PATIENT, null, POLICY, START),
          AppointmentErrorCode.ILLEGAL_TRANSITION);
    }
  }

  @Nested
  class Teleconsultation {

    @Test
    void leMedecinDemarreDixMinutesAvant() {
      Appointment appointment = AppointmentFixtures.confirmed();
      Instant at = START.minus(Duration.ofMinutes(10));
      appointment.startConsultation(DOCTOR, "salle-1", WINDOW, at);

      assertThat(appointment.status()).isEqualTo(AppointmentStatus.IN_PROGRESS);
      assertThat(appointment.consultation())
          .hasValueSatisfying(c -> {
            assertThat(c.roomName()).isEqualTo("salle-1");
            assertThat(c.startedAt()).isEqualTo(at);
            assertThat(c.endedAt()).isEmpty();
          });
      assertThat(appointment.pullEvents()).singleElement().isInstanceOf(ConsultationStarted.class);
    }

    @Test
    void refuseUnDemarrageTropTotOuTropTard() {
      Instant tooEarly = START.minus(Duration.ofMinutes(10)).minusSeconds(1);
      Instant tooLate = START.plus(Duration.ofMinutes(30)).plusSeconds(1);
      assertError(
          () -> AppointmentFixtures.confirmed().startConsultation(DOCTOR, "s", WINDOW, tooEarly),
          AppointmentErrorCode.OUTSIDE_CONSULTATION_WINDOW);
      assertError(
          () -> AppointmentFixtures.confirmed().startConsultation(DOCTOR, "s", WINDOW, tooLate),
          AppointmentErrorCode.OUTSIDE_CONSULTATION_WINDOW);
    }

    @Test
    void unRendezVousEnAttenteNeDemarrePas() {
      assertError(
          () -> AppointmentFixtures.pending().startConsultation(DOCTOR, "s", WINDOW, START),
          AppointmentErrorCode.ILLEGAL_TRANSITION);
    }

    @Test
    void seulLeMedecinDemarreEtTermine() {
      assertError(
          () -> AppointmentFixtures.confirmed().startConsultation(PATIENT, "s", WINDOW, START),
          AppointmentErrorCode.FORBIDDEN);
      assertError(
          () -> AppointmentFixtures.inProgress().complete(PATIENT, START),
          AppointmentErrorCode.FORBIDDEN);
    }

    @Test
    void leMedecinTermineLaConsultation() {
      Appointment appointment = AppointmentFixtures.inProgress();
      Instant end = START.plus(Duration.ofMinutes(25));
      appointment.complete(DOCTOR, end);

      assertThat(appointment.status()).isEqualTo(AppointmentStatus.COMPLETED);
      assertThat(appointment.consultation().flatMap(Consultation::endedAt)).contains(end);
      assertThat(appointment.pullEvents())
          .singleElement()
          .isInstanceOf(ConsultationCompleted.class);
    }
  }

  @Nested
  class AbsenceEtRappel {

    @Test
    void passeEnAbsenceApresLaFenetre() {
      Appointment appointment = AppointmentFixtures.confirmed();
      appointment.markNoShow(WINDOW, START.plus(Duration.ofMinutes(31)));

      assertThat(appointment.status()).isEqualTo(AppointmentStatus.NO_SHOW);
      assertThat(appointment.pullEvents()).singleElement().isInstanceOf(AppointmentNoShow.class);
    }

    @Test
    void pasDAbsenceTantQueLaFenetreEstOuverte() {
      assertError(
          () ->
              AppointmentFixtures.confirmed()
                  .markNoShow(WINDOW, START.plus(Duration.ofMinutes(30))),
          AppointmentErrorCode.OUTSIDE_CONSULTATION_WINDOW);
    }

    @Test
    void pasDAbsencePourUnRendezVousEnAttente() {
      assertError(
          () -> AppointmentFixtures.pending().markNoShow(WINDOW, START.plus(Duration.ofHours(1))),
          AppointmentErrorCode.ILLEGAL_TRANSITION);
    }

    @Test
    void leRappelNEstEnvoyeQuUneFois() {
      Appointment appointment = AppointmentFixtures.confirmed();
      Instant at = START.minus(Duration.ofHours(24));

      assertThat(appointment.markReminderDue(at)).isTrue();
      assertThat(appointment.markReminderDue(at)).isFalse();
      assertThat(appointment.reminderSentAt()).contains(at);
      assertThat(appointment.pullEvents())
          .singleElement()
          .isInstanceOf(AppointmentReminderDue.class);
    }

    @Test
    void pasDeRappelPourUnRendezVousNonConfirme() {
      assertThat(AppointmentFixtures.pending().markReminderDue(BOOKED_AT)).isFalse();
    }
  }

  @Nested
  class EvenementsEtIdentite {

    @Test
    void pullEventsVideLaListe() {
      Appointment appointment = Appointment.book(ID, PATIENT, DOCTOR, SLOT, REASON, BOOKED_AT);
      assertThat(appointment.pullEvents()).hasSize(1);
      assertThat(appointment.pullEvents()).isEmpty();
    }

    @Test
    void lesEvenementsPortentLesIdentifiantsEtLHoraire() {
      Appointment appointment = AppointmentFixtures.pending();
      appointment.confirm(DOCTOR, BOOKED_AT);
      AppointmentEvent event = appointment.pullEvents().getFirst();

      assertThat(event.appointmentId()).isEqualTo(ID);
      assertThat(event.patientId()).isEqualTo(PATIENT);
      assertThat(event.doctorId()).isEqualTo(DOCTOR);
      assertThat(event.startAt()).isEqualTo(START);
      assertThat(event.occurredAt()).isEqualTo(BOOKED_AT);
    }

    @Test
    void restoreReconstruitSansEvenement() {
      Consultation consultation = Consultation.restore("salle-1", START, null);
      Appointment appointment =
          Appointment.restore(
              ID,
              PATIENT,
              DOCTOR,
              SLOT,
              REASON,
              AppointmentStatus.IN_PROGRESS,
              null,
              null,
              consultation);

      assertThat(appointment.pullEvents()).isEmpty();
      assertThat(appointment.consultation()).contains(consultation);
      assertThat(appointment.id()).isEqualTo(ID);
      assertThat(appointment.patientId()).isEqualTo(PATIENT);
      assertThat(appointment.doctorId()).isEqualTo(DOCTOR);
      assertThat(appointment.slot()).isEqualTo(SLOT);
    }

    @Test
    void participantsEtEgalite() {
      Appointment appointment = AppointmentFixtures.pending();
      assertThat(appointment.isParticipant(PATIENT)).isTrue();
      assertThat(appointment.isParticipant(DOCTOR)).isTrue();
      assertThat(appointment.isParticipant(OTHER)).isFalse();
      assertThat(appointment).isEqualTo(AppointmentFixtures.confirmed()).isNotEqualTo("autre");
      assertThat(appointment.hashCode()).isEqualTo(ID.hashCode());
    }

    @Test
    void uneConsultationSansSalleEstRefusee() {
      assertThatThrownBy(() -> Consultation.restore(" ", START, null))
          .isInstanceOf(IllegalArgumentException.class);
    }
  }
}
