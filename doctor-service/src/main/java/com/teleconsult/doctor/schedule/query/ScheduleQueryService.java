package com.teleconsult.doctor.schedule.query;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.repository.DoctorProfileRepository;
import com.teleconsult.doctor.schedule.repository.DoctorAbsenceRepository;
import com.teleconsult.doctor.schedule.repository.WeeklySlotRepository;
import com.teleconsult.doctor.support.DoctorErrorCode;
import com.teleconsult.doctor.support.DoctorException;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Lecture de l'agenda complet du medecin. */
@Service
public class ScheduleQueryService {

  private final DoctorProfileRepository profiles;
  private final WeeklySlotRepository weeklySlots;
  private final DoctorAbsenceRepository absences;

  public ScheduleQueryService(
      DoctorProfileRepository profiles,
      WeeklySlotRepository weeklySlots,
      DoctorAbsenceRepository absences) {
    this.profiles = profiles;
    this.weeklySlots = weeklySlots;
    this.absences = absences;
  }

  @Transactional(readOnly = true)
  public ScheduleResponse schedule(UUID doctorId) {
    DoctorProfile profile = profiles.findById(doctorId).orElseThrow(ScheduleQueryService::notFound);
    List<ScheduleResponse.WeeklySlotView> slots =
        weeklySlots.findByDoctorId(doctorId).stream()
            .map(ScheduleResponse.WeeklySlotView::from)
            .toList();
    List<AbsenceResponse> absenceViews =
        absences.findByDoctorId(doctorId).stream().map(AbsenceResponse::from).toList();
    return new ScheduleResponse(
        profile.id(),
        profile.version(),
        profile.timezone(),
        profile.slotDurationMinutes(),
        slots,
        absenceViews);
  }

  private static DoctorException notFound() {
    return new DoctorException(DoctorErrorCode.PROFILE_NOT_FOUND, "Fiche medecin introuvable.");
  }
}
