package com.teleconsult.doctor.schedule.query;

import com.teleconsult.doctor.schedule.model.WeeklySlot;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Agenda complet du medecin : fuseau, duree de creneau, creneaux hebdomadaires et absences. */
public record ScheduleResponse(
    UUID doctorId,
    long version,
    String timezone,
    int slotDurationMinutes,
    List<WeeklySlotView> weeklySlots,
    List<AbsenceResponse> absences) {

  public record WeeklySlotView(DayOfWeek dayOfWeek, LocalTime start, LocalTime end) {

    public static WeeklySlotView from(WeeklySlot slot) {
      return new WeeklySlotView(slot.dayOfWeek(), slot.startTime(), slot.endTime());
    }
  }
}
