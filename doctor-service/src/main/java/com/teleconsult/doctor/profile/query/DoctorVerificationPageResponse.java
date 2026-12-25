package com.teleconsult.doctor.profile.query;

import java.util.List;

/**
 * Page de fiches completes pour l'administration. Contrat :
 * contracts/http/doctor/doctor-verification-page.schema.json.
 */
public record DoctorVerificationPageResponse(
    List<DoctorMeResponse> content, int page, int size, long totalElements) {}
