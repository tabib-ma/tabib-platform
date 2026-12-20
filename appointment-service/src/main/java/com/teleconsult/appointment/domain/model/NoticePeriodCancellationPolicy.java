package com.teleconsult.appointment.domain.model;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * Annulation permise jusqu'à un délai avant le début (2 h par défaut, réglable par
 * tabib.appointment.cancellation-deadline dans config-repo).
 */
public record NoticePeriodCancellationPolicy(Duration notice) implements CancellationPolicy {

  public static final Duration DEFAULT_NOTICE = Duration.ofHours(2);

  /** Vérifie que le délai est positif ou nul. */
  public NoticePeriodCancellationPolicy {
    Objects.requireNonNull(notice, "notice");
    if (notice.isNegative()) {
      throw new IllegalArgumentException("notice ne peut pas être négatif");
    }
  }

  public static NoticePeriodCancellationPolicy twoHoursBefore() {
    return new NoticePeriodCancellationPolicy(DEFAULT_NOTICE);
  }

  @Override
  public boolean canCancel(TimeSlot slot, Instant now) {
    return !now.isAfter(slot.startAt().minus(notice));
  }
}
