package com.teleconsult.auth.mfa.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

/** Corps de POST /api/auth/mfa/confirm : premier code TOTP pour activer la MFA. */
public record MfaConfirmRequest(@NotBlank @Pattern(regexp = "^[0-9]{6}$") String code) {}
