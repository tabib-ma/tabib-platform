package com.teleconsult.appointment.domain.port;

import java.util.Optional;
import java.util.UUID;

/**
 * Port vers doctor-service pour l'affichage : donne le nom public d'un médecin. La lecture reste
 * tolérante : sans nom (médecin inconnu ou service indisponible), l'appelant laisse le champ vide
 * et ne fait jamais échouer la consultation.
 */
public interface DoctorDirectoryPort {

  /**
   * Nom public du médecin, vide s'il est inconnu.
   *
   * @throws com.teleconsult.platform.errors.TechnicalException si doctor-service échoue pour ce
   *     médecin ou ne répond pas ; après un silence, l'échec est immédiat, le temps d'une pause
   */
  Optional<String> displayName(UUID doctorId);
}
