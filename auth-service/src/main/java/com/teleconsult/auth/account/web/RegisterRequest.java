package com.teleconsult.auth.account.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Corps de POST /api/auth/register (le role ADMIN n'est jamais demandable). */
public record RegisterRequest(
    @Email @NotBlank @Size(max = 254) String email,
    @NotBlank @Size(min = 12, max = 128) String password,
    @NotBlank @Size(max = 80) String firstName,
    @NotBlank @Size(max = 80) String lastName,
    @Pattern(regexp = "^\\+[1-9][0-9]{7,14}$") String phone,
    @NotBlank @Pattern(regexp = "PATIENT|DOCTOR") String role) {}
