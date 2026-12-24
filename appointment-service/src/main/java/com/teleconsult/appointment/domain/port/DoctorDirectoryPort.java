package com.teleconsult.appointment.domain.port;

import java.util.Optional;
import java.util.UUID;

/**
 * Port vers doctor-service pour l'affichage : donne le nom public d'un medecin. La lecture reste
 * tolerante : un nom absent (medecin inconnu ou service indisponible) laisse simplement le champ
 * vide, sans faire echouer la consultation.
 */
public interface DoctorDirectoryPort {

  Optional<String> displayName(UUID doctorId);
}
