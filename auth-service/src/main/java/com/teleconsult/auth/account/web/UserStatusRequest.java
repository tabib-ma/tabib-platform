package com.teleconsult.auth.account.web;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** Contrat : contracts/http/auth/user-status-request.schema.json. */
public record UserStatusRequest(@NotNull @Pattern(regexp = "ACTIVE|DISABLED") String status) {}
