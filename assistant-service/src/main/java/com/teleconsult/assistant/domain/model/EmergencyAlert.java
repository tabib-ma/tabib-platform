package com.teleconsult.assistant.domain.model;

/** Alerte d'urgence : elle remplace toute orientation. */
public record EmergencyAlert(String message, String emergencyNumber)
    implements OrientationOutcome {}
