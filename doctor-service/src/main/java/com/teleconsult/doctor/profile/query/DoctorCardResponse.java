package com.teleconsult.doctor.profile.query;

import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.specialty.service.SpecialtyResponse;
import java.util.List;

/** Ligne de recherche de medecins (medecins VERIFIED seulement). */
public record DoctorCardResponse(
    String id,
    String displayName,
    List<SpecialtyResponse> specialties,
    String consultationMode,
    int slotDurationMinutes) {

  public static DoctorCardResponse from(DoctorProfile profile) {
    List<SpecialtyResponse> specialties =
        profile.specialties().stream().map(SpecialtyResponse::from).toList();
    return new DoctorCardResponse(
        profile.id().toString(),
        profile.displayName(),
        specialties,
        profile.consultationMode().name(),
        profile.slotDurationMinutes());
  }
}
