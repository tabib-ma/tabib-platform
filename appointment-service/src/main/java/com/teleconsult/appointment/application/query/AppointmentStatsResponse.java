package com.teleconsult.appointment.application.query;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Statistiques quotidiennes des rendez-vous sur une periode (GET admin stats). */
public record AppointmentStatsResponse(LocalDate from, LocalDate to, List<DayStats> days) {

  public record DayStats(LocalDate day, Map<String, Long> counts) {}
}
