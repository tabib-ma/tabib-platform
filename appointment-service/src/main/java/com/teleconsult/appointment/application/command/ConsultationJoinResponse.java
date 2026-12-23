package com.teleconsult.appointment.application.command;

import java.time.Instant;

/** Acces a la salle de teleconsultation : URL et heure de fermeture de la fenetre. */
public record ConsultationJoinResponse(String roomUrl, Instant availableUntil) {}
