package com.teleconsult.doctor.profile.query;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.specialty.service.SpecialtyResponse;
import java.util.List;

/** Fiche publique d'un medecin (sans numero d'inscription ni statut interne). */
public record DoctorProfileResponse(
    String id,
    String displayName,
    List<SpecialtyResponse> specialties,
    String consultationMode,
    int slotDurationMinutes,
    String bio) {

  public static DoctorProfileResponse from(DoctorProfile profile) {
    List<SpecialtyResponse> specialties =
        profile.specialties().stream().map(SpecialtyResponse::from).toList();
    return new DoctorProfileResponse(
        profile.id().toString(),
        profile.displayName(),
        specialties,
        profile.consultationMode().name(),
        profile.slotDurationMinutes(),
        profile.bio());
  }
}
