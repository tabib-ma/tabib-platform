package com.teleconsult.doctor.schedule.command;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.repository.DoctorProfileRepository;
import com.teleconsult.doctor.schedule.model.DoctorAbsence;
import com.teleconsult.doctor.schedule.model.WeeklySlot;
import com.teleconsult.doctor.schedule.query.AbsenceResponse;
import com.teleconsult.doctor.schedule.repository.DoctorAbsenceRepository;
import com.teleconsult.doctor.schedule.repository.WeeklySlotRepository;
import com.teleconsult.doctor.support.DoctorErrorCode;
import com.teleconsult.doctor.support.DoctorException;
import java.time.DateTimeException;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Ecriture de l'agenda du medecin : remplacement des creneaux et gestion des absences. */
@Service
public class ScheduleCommandService {

  private final DoctorProfileRepository profiles;
  private final WeeklySlotRepository weeklySlots;
  private final DoctorAbsenceRepository absences;

  public ScheduleCommandService(
      DoctorProfileRepository profiles,
      WeeklySlotRepository weeklySlots,
      DoctorAbsenceRepository absences) {
    this.profiles = profiles;
    this.weeklySlots = weeklySlots;
    this.absences = absences;
  }

  @Transactional
  public void replaceSchedule(
      UUID doctorId, String timezone, int slotDurationMinutes, List<WeeklySlotInput> slots) {
    DoctorProfile profile =
        profiles
            .findByIdForScheduleUpdate(doctorId)
            .orElseThrow(ScheduleCommandService::profileNotFound);
    validateTimezone(timezone);
    validateSlots(slots);
    profile.updateSchedule(timezone, slotDurationMinutes);
    weeklySlots.deleteByDoctorId(doctorId);
    for (WeeklySlotInput input : slots) {
      WeeklySlot slot =
          new WeeklySlot(
              UUID.randomUUID(), doctorId, input.dayOfWeek(), input.start(), input.end());
      weeklySlots.save(slot);
    }
  }

  @Transactional
  public AbsenceResponse addAbsence(UUID doctorId, Instant from, Instant to, String reason) {
    if (from == null || to == null || !from.isBefore(to)) {
      throw new DoctorException(DoctorErrorCode.ABSENCE_INVALID, "Intervalle d'absence invalide.");
    }
    DoctorAbsence absence =
        absences.save(new DoctorAbsence(UUID.randomUUID(), doctorId, from, to, reason));
    return AbsenceResponse.from(absence);
  }

  @Transactional
  public void removeAbsence(UUID doctorId, UUID absenceId) {
    DoctorAbsence absence =
        absences.findById(absenceId).orElseThrow(ScheduleCommandService::absenceNotFound);
    if (!absence.doctorId().equals(doctorId)) {
      throw new DoctorException(DoctorErrorCode.NOT_FOUND, "Absence introuvable.");
    }
    absences.delete(absence);
  }

  private static void validateTimezone(String timezone) {
    try {
      ZoneId.of(timezone);
    } catch (DateTimeException invalidZone) {
      throw new DoctorException(DoctorErrorCode.SCHEDULE_INVALID, "Fuseau horaire invalide.");
    }
  }

  private static void validateSlots(List<WeeklySlotInput> slots) {
    Map<DayOfWeek, List<WeeklySlotInput>> byDay = new EnumMap<>(DayOfWeek.class);
    for (WeeklySlotInput input : slots) {
      if (input.start() == null || input.end() == null || !input.start().isBefore(input.end())) {
        throw new DoctorException(
            DoctorErrorCode.SCHEDULE_INVALID, "Creneau hebdomadaire invalide.");
      }
      byDay.computeIfAbsent(input.dayOfWeek(), day -> new ArrayList<>()).add(input);
    }
    for (List<WeeklySlotInput> daySlots : byDay.values()) {
      daySlots.sort(Comparator.comparing(WeeklySlotInput::start));
      for (int i = 1; i < daySlots.size(); i++) {
        if (daySlots.get(i).start().isBefore(daySlots.get(i - 1).end())) {
          throw new DoctorException(
              DoctorErrorCode.SCHEDULE_OVERLAP, "Creneaux qui se chevauchent.");
        }
      }
    }
  }

  private static DoctorException profileNotFound() {
    return new DoctorException(DoctorErrorCode.PROFILE_NOT_FOUND, "Fiche medecin introuvable.");
  }

  private static DoctorException absenceNotFound() {
    return new DoctorException(DoctorErrorCode.NOT_FOUND, "Absence introuvable.");
  }
}
