package com.teleconsult.doctor.schedule.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;

/** Corps de PUT /api/doctors/me/schedule : remplace tout l'agenda hebdomadaire. */
public record ScheduleRequest(
    @NotBlank String timezone,
    @Min(10) @Max(120) int slotDurationMinutes,
    @NotNull @Size(max = 28) @Valid List<WeeklySlotRequest> weeklySlots) {

  public record WeeklySlotRequest(
      @NotNull DayOfWeek dayOfWeek, @NotNull LocalTime start, @NotNull LocalTime end) {}
}
