package com.teleconsult.platform.errors;

/** Code d'erreur stable, au format SERVICE_CAUSE (ex. APPT_SLOT_TAKEN). */
public interface ErrorCode {

  /** Code lu par le front, jamais traduit. */
  String code();

  /** Statut HTTP associé. */
  int httpStatus();
}
