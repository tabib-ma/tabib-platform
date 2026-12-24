package com.teleconsult.auth.login.service;

/** Resultat d'une connexion : soit les jetons, soit une demande de MFA (mfaToken). */
public record LoginResult(
    boolean mfaRequired, String mfaToken, String accessToken, String refreshToken, long expiresIn) {

  static LoginResult tokens(String accessToken, String refreshToken, long expiresIn) {
    return new LoginResult(false, null, accessToken, refreshToken, expiresIn);
  }

  static LoginResult mfaRequired(String mfaToken) {
    return new LoginResult(true, mfaToken, null, null, 0);
  }
}
