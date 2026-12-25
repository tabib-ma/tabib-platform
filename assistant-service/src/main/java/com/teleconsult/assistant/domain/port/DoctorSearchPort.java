package com.teleconsult.assistant.domain.port;

import com.teleconsult.assistant.domain.model.DoctorCard;
import java.util.List;

/** Lit les spécialités actives et leurs médecins vérifiés. */
public interface DoctorSearchPort {

  List<DoctorCard.Specialty> activeSpecialties();

  List<DoctorCard> verifiedDoctors(String specialtyCode, int limit);
}
