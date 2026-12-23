package com.teleconsult.auth.mfa.service;

import java.util.List;

/** Reponse de POST /api/auth/mfa/confirm : 10 codes de secours, montres une seule fois. */
public record MfaConfirmResponse(List<String> recoveryCodes) {}
