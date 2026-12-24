package com.teleconsult.doctor.schedule.service;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import com.teleconsult.doctor.profile.repository.DoctorProfileRepository;
import com.teleconsult.doctor.schedule.model.DoctorAbsence;
import com.teleconsult.doctor.schedule.model.WeeklySlot;
import com.teleconsult.doctor.schedule.repository.DoctorAbsenceRepository;
import com.teleconsult.doctor.schedule.repository.WeeklySlotRepository;
import com.teleconsult.doctor.support.DoctorErrorCode;
import com.teleconsult.doctor.support.DoctorException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Genere les creneaux theoriques d'un medecin a partir de son horaire et de ses absences. Contrat :
 * contracts/http/doctor/available-slots.schema.json.
 */
@Service
public class SlotsService {

  private static final Duration MAX_RANGE = Duration.ofDays(14);

  private final DoctorProfileRepository profileRepository;
  private final WeeklySlotRepository weeklySlotRepository;
  private final DoctorAbsenceRepository absenceRepository;

  public SlotsService(
      DoctorProfileRepository profileRepository,
      WeeklySlotRepository weeklySlotRepository,
      DoctorAbsenceRepository absenceRepository) {
    this.profileRepository = profileRepository;
    this.weeklySlotRepository = weeklySlotRepository;
    this.absenceRepository = absenceRepository;
  }

  /** Creneaux disponibles entre deux instants (14 jours maximum). */
  @Transactional(readOnly = true)
  public AvailableSlotsResponse availableSlots(UUID doctorId, Instant from, Instant to) {
    validateRange(from, to);
    DoctorProfile doctor = verifiedDoctor(doctorId);
    ZoneId zone = ZoneId.of(doctor.timezone());
    int duration = doctor.slotDurationMinutes();
    List<WeeklySlot> weekly = weeklySlotRepository.findByDoctorId(doctorId);
    List<DoctorAbsence> absences = absenceRepository.findByDoctorId(doctorId);
    List<AvailableSlotsResponse.Slot> slots = generate(weekly, absences, zone, duration, from, to);
    return new AvailableSlotsResponse(doctorId.toString(), duration, slots);
  }

  private static void validateRange(Instant from, Instant to) {
    if (from == null || to == null || !to.isAfter(from)) {
      throw new DoctorException(DoctorErrorCode.SLOTS_RANGE_TOO_LONG, "Intervalle invalide.");
    }
    if (Duration.between(from, to).compareTo(MAX_RANGE) > 0) {
      throw new DoctorException(DoctorErrorCode.SLOTS_RANGE_TOO_LONG, "Intervalle trop long.");
    }
  }

  private DoctorProfile verifiedDoctor(UUID doctorId) {
    return profileRepository
        .findByIdAndVerificationStatus(doctorId, VerificationStatus.VERIFIED)
        .orElseThrow(() -> new DoctorException(DoctorErrorCode.NOT_FOUND, "Medecin introuvable."));
  }

  private static List<AvailableSlotsResponse.Slot> generate(
      List<WeeklySlot> weekly,
      List<DoctorAbsence> absences,
      ZoneId zone,
      int duration,
      Instant from,
      Instant to) {
    List<AvailableSlotsResponse.Slot> result = new ArrayList<>();
    LocalDate day = from.atZone(zone).toLocalDate();
    LocalDate last = to.atZone(zone).toLocalDate();
    while (!day.isAfter(last)) {
      for (WeeklySlot slot : weekly) {
        if (slot.dayOfWeek() == day.getDayOfWeek()) {
          addDaySlots(result, slot, day, zone, duration, absences, from, to);
        }
      }
      day = day.plusDays(1);
    }
    result.sort(Comparator.comparing(AvailableSlotsResponse.Slot::startAt));
    return result;
  }

  private static void addDaySlots(
      List<AvailableSlotsResponse.Slot> result,
      WeeklySlot slot,
      LocalDate day,
      ZoneId zone,
      int duration,
      List<DoctorAbsence> absences,
      Instant from,
      Instant to) {
    ZonedDateTime cursor = ZonedDateTime.of(day, slot.startTime(), zone);
    ZonedDateTime limit = ZonedDateTime.of(day, slot.endTime(), zone);
    while (!cursor.plusMinutes(duration).isAfter(limit)) {
      Instant start = cursor.toInstant();
      Instant end = cursor.plusMinutes(duration).toInstant();
      if (!start.isBefore(from) && !end.isAfter(to) && free(absences, start, end)) {
        result.add(new AvailableSlotsResponse.Slot(start.toString(), end.toString()));
      }
      cursor = cursor.plusMinutes(duration);
    }
  }

  private static boolean free(List<DoctorAbsence> absences, Instant start, Instant end) {
    for (DoctorAbsence absence : absences) {
      if (absence.overlaps(start, end)) {
        return false;
      }
    }
    return true;
  }
}
