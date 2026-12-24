package com.teleconsult.auth.login.web;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de POST /api/auth/login. */
public record LoginRequest(
    @Email @NotBlank @Size(max = 254) String email, @NotBlank @Size(max = 128) String password) {}
