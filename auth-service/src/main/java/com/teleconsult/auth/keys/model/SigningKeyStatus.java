package com.teleconsult.auth.keys.model;

/** Etat d'une cle de signature pour la rotation. */
public enum SigningKeyStatus {
  ACTIVE,
  VERIFY_ONLY,
  RETIRED
}
