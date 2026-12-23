package com.teleconsult.doctor.profile.query;

import java.util.List;

/** Page de resultats de recherche de medecins. */
public record DoctorPageResponse(
    List<DoctorCardResponse> content, int page, int size, long totalElements) {}
