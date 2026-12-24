package com.teleconsult.auth.login.web;

/** Reponse de login quand la MFA est active : jeton court a echanger sur /api/auth/mfa/verify. */
public record MfaRequiredResponse(boolean mfaRequired, String mfaToken) {}
