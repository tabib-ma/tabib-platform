package com.teleconsult.auth.mfa.web;

import jakarta.validation.constraints.NotBlank;

/** Corps de POST /api/auth/mfa/verify : le jeton MFA plus un code TOTP ou un code de secours. */
public record MfaVerifyRequest(@NotBlank String mfaToken, String code, String recoveryCode) {}
