package com.teleconsult.doctor.schedule.command;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** Un creneau hebdomadaire demande par le medecin. */
public record WeeklySlotInput(DayOfWeek dayOfWeek, LocalTime start, LocalTime end) {}
