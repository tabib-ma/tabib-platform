package com.teleconsult.auth.mfa.service;

/** Reponse de POST /api/auth/mfa/setup : QR en PNG base64 et cle pour la saisie manuelle. */
public record MfaSetupResponse(String qrCodePngBase64, String manualEntryKey) {}
