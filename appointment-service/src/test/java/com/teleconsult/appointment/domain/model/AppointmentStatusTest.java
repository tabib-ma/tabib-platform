package com.teleconsult.appointment.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.teleconsult.appointment.domain.exception.AppointmentException;
import java.util.EnumSet;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Table des transitions du doc §7.2 : tout ce qui n'y figure pas est interdit. */
class AppointmentStatusTest {

  @ParameterizedTest
  @CsvSource({
    "PENDING, CONFIRMED",
    "PENDING, REJECTED",
    "PENDING, CANCELLED",
    "CONFIRMED, CANCELLED",
    "CONFIRMED, IN_PROGRESS",
    "CONFIRMED, NO_SHOW",
    "IN_PROGRESS, COMPLETED"
  })
  void transitionsAutorisees(AppointmentStatus from, AppointmentStatus to) {
    assertThat(from.transitionTo(to)).isEqualTo(to);
  }

  @ParameterizedTest
  @EnumSource(AppointmentStatus.class)
  void toutLeResteEstInterdit(AppointmentStatus from) {
    EnumSet<AppointmentStatus> forbidden = EnumSet.allOf(AppointmentStatus.class);
    forbidden.removeAll(from.next());
    for (AppointmentStatus to : forbidden) {
      assertThatThrownBy(() -> from.transitionTo(to)).isInstanceOf(AppointmentException.class);
    }
  }

  @ParameterizedTest
  @EnumSource(
      value = AppointmentStatus.class,
      names = {"PENDING", "CONFIRMED", "IN_PROGRESS"})
  void lesStatutsActifsOccupentLeCreneau(AppointmentStatus status) {
    assertThat(status.holdsSlot()).isTrue();
  }

  @ParameterizedTest
  @EnumSource(
      value = AppointmentStatus.class,
      names = {"REJECTED", "CANCELLED", "COMPLETED", "NO_SHOW"})
  void lesStatutsFinauxLiberentLeCreneauEtNOntPasDeSuite(AppointmentStatus status) {
    assertThat(status.holdsSlot()).isFalse();
    assertThat(status.next()).isEmpty();
  }
}
