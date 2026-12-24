package com.teleconsult.assistant.domain.port;

import com.teleconsult.assistant.domain.model.DoctorCard;
import java.util.List;

/** Cherche les médecins vérifiés d'une spécialité. */
public interface DoctorSearchPort {

  List<DoctorCard> verifiedDoctors(String specialtyCode, int limit);
}
