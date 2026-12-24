package com.teleconsult.auth.login.web;

/** Reponse jetons : l'access token dans le corps, le refresh en cookie HttpOnly. */
public record TokenResponse(String accessToken, String tokenType, int expiresIn) {

  public static TokenResponse bearer(String accessToken, long expiresIn) {
    return new TokenResponse(accessToken, "Bearer", (int) expiresIn);
  }
}
