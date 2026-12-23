package com.teleconsult.doctor.profile.query;

import com.teleconsult.doctor.profile.model.ConsultationMode;
import com.teleconsult.doctor.profile.model.DoctorProfile;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import com.teleconsult.doctor.specialty.service.SpecialtyResponse;
import java.util.List;
import java.util.UUID;

/** Fiche complete vue par le medecin lui-meme (GET/PUT /api/doctors/me). */
public record DoctorMeResponse(
    UUID id,
    String displayName,
    List<SpecialtyResponse> specialties,
    ConsultationMode consultationMode,
    int slotDurationMinutes,
    String bio,
    String licenseNumber,
    VerificationStatus verificationStatus,
    long version) {

  public static DoctorMeResponse from(DoctorProfile profile) {
    List<SpecialtyResponse> specialties =
        profile.specialties().stream().map(SpecialtyResponse::from).toList();
    return new DoctorMeResponse(
        profile.id(),
        profile.displayName(),
        specialties,
        profile.consultationMode(),
        profile.slotDurationMinutes(),
        profile.bio(),
        profile.licenseNumber(),
        profile.verificationStatus(),
        profile.version());
  }
}
