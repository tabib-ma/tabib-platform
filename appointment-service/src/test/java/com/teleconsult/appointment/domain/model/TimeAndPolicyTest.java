package com.teleconsult.appointment.domain.model;

import static com.teleconsult.appointment.domain.model.AppointmentFixtures.SLOT;
import static com.teleconsult.appointment.domain.model.AppointmentFixtures.START;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/** Créneau, politique d'annulation et fenêtre de téléconsultation. */
class TimeAndPolicyTest {

  @Test
  void unCreneauDoitFinirApresSonDebut() {
    assertThatThrownBy(() -> new TimeSlot(START, START))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new TimeSlot(null, START)).isInstanceOf(NullPointerException.class);
  }

  @Test
  void chevauchementEtBordABord() {
    TimeSlot next = TimeSlot.of(SLOT.endAt(), Duration.ofMinutes(30));
    TimeSlot inside = TimeSlot.of(START.plus(Duration.ofMinutes(10)), Duration.ofMinutes(5));

    assertThat(SLOT.overlaps(next)).isFalse();
    assertThat(SLOT.overlaps(inside)).isTrue();
    assertThat(inside.overlaps(SLOT)).isTrue();
    assertThat(SLOT.duration()).isEqualTo(Duration.ofMinutes(30));
    assertThat(SLOT.startsAfter(START.minusSeconds(1))).isTrue();
    assertThat(SLOT.startsAfter(START)).isFalse();
  }

  @Test
  void annulationJusquADeuxHeuresAvantPile() {
    CancellationPolicy policy = NoticePeriodCancellationPolicy.twoHoursBefore();
    Instant limit = START.minus(Duration.ofHours(2));

    assertThat(policy.canCancel(SLOT, limit)).isTrue();
    assertThat(policy.canCancel(SLOT, limit.plusSeconds(1))).isFalse();
  }

  @Test
  void leDelaiDAnnulationEstReglableMaisPasNegatif() {
    assertThat(new NoticePeriodCancellationPolicy(Duration.ZERO).canCancel(SLOT, START)).isTrue();
    assertThatThrownBy(() -> new NoticePeriodCancellationPolicy(Duration.ofMinutes(-1)))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void fenetreStandardDixMinutesAvantTrenteApres() {
    ConsultationWindow window = ConsultationWindow.standard();

    assertThat(window.opensAt(SLOT)).isEqualTo(START.minus(Duration.ofMinutes(10)));
    assertThat(window.closesAt(SLOT)).isEqualTo(START.plus(Duration.ofMinutes(30)));
    assertThat(window.isOpen(SLOT, window.opensAt(SLOT))).isTrue();
    assertThat(window.isOpen(SLOT, window.closesAt(SLOT))).isTrue();
    assertThat(window.isOpen(SLOT, window.closesAt(SLOT).plusSeconds(1))).isFalse();
  }

  @Test
  void uneFenetreNegativeEstRefusee() {
    assertThatThrownBy(() -> new ConsultationWindow(Duration.ofMinutes(-1), Duration.ZERO))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
