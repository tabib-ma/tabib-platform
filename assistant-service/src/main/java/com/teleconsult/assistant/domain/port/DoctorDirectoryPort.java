package com.teleconsult.assistant.domain.port;

import java.util.List;

/**
 * Fournit les medecins VERIFIED d'une specialite (fiches telles que renvoyees par doctor-service).
 */
public interface DoctorDirectoryPort {

  List<Object> findVerified(String specialtyCode, int limit);
}
