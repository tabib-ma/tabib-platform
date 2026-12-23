package com.teleconsult.auth.account.web;

import com.teleconsult.auth.account.model.UserStatus;
import jakarta.validation.constraints.NotNull;

/** Corps de PATCH /api/admin/users/{id}/status : ACTIVE ou DISABLED. */
public record UserStatusRequest(@NotNull UserStatus status) {}
