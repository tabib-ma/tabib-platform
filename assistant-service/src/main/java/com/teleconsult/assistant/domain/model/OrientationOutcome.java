package com.teleconsult.assistant.domain.model;

/**
 * Issue d'une orientation, miroir du oneOf de
 * contracts/http/assistant/orientation-response.schema.json.
 */
public sealed interface OrientationOutcome permits EmergencyAlert, SpecialtySuggestion {}
