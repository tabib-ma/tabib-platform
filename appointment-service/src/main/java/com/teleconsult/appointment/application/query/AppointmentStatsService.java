package com.teleconsult.appointment.application.query;

import com.teleconsult.appointment.domain.model.AppointmentSnapshot;
import com.teleconsult.appointment.domain.port.AppointmentRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Agrege les rendez-vous par jour et par statut sur une periode, pour l'administration. */
@Service
public class AppointmentStatsService {

  private final AppointmentRepository repository;

  public AppointmentStatsService(AppointmentRepository repository) {
    this.repository = repository;
  }

  @Transactional(readOnly = true)
  public AppointmentStatsResponse between(LocalDate from, LocalDate to) {
    Instant fromInstant = from.atStartOfDay(ZoneOffset.UTC).toInstant();
    Instant toInstant = to.plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant();
    Map<LocalDate, Map<String, Long>> byDay = new TreeMap<>();
    for (AppointmentSnapshot snapshot : repository.findBetween(fromInstant, toInstant)) {
      LocalDate day = snapshot.startAt().atZone(ZoneOffset.UTC).toLocalDate();
      byDay
          .computeIfAbsent(day, key -> new TreeMap<>())
          .merge(snapshot.status().name(), 1L, Long::sum);
    }
    List<AppointmentStatsResponse.DayStats> days =
        byDay.entrySet().stream()
            .map(entry -> new AppointmentStatsResponse.DayStats(entry.getKey(), entry.getValue()))
            .toList();
    return new AppointmentStatsResponse(from, to, days);
  }
}
