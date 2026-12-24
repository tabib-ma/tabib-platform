package com.teleconsult.doctor.schedule.query;

import com.teleconsult.doctor.schedule.model.WeeklySlot;
import java.time.DayOfWeek;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

/**
 * Agenda complet du medecin : fuseau, duree de creneau, creneaux hebdomadaires et absences. Contrat
 * : contracts/http/doctor/schedule.schema.json.
 */
public record ScheduleResponse(
    UUID doctorId,
    long version,
    String timezone,
    int slotDurationMinutes,
    List<WeeklySlotView> weeklySlots,
    List<AbsenceResponse> absences) {

  private static final DateTimeFormatter HOUR_MINUTE = DateTimeFormatter.ofPattern("HH:mm");

  public record WeeklySlotView(DayOfWeek dayOfWeek, String start, String end) {

    public static WeeklySlotView from(WeeklySlot slot) {
      return new WeeklySlotView(
          slot.dayOfWeek(),
          slot.startTime().format(HOUR_MINUTE),
          slot.endTime().format(HOUR_MINUTE));
    }
  }
}
