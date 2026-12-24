package com.teleconsult.auth.account.web;

import com.teleconsult.auth.account.service.UserProfileResponse;
import java.util.List;

/** Contrat : contracts/http/auth/user-page.schema.json. */
public record UserPage(List<UserProfileResponse> content, int page, int size, long totalElements) {}
