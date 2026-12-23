package com.teleconsult.auth.account.service;

import java.util.List;

/** Page d'utilisateurs renvoyee par l'administration (GET /api/admin/users). */
public record UserPageResponse(
    List<UserProfileResponse> content, int page, int size, long totalElements) {}
