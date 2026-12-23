package com.teleconsult.auth.account.web;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserStatus;
import com.teleconsult.auth.account.service.UserAdminService;
import com.teleconsult.auth.account.service.UserPageResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Administration des comptes, reservee aux administrateurs (securite : ROLE_ADMIN). */
@RestController
@RequestMapping("/api/admin/users")
class AdminUserController {

  private final UserAdminService service;

  AdminUserController(UserAdminService service) {
    this.service = service;
  }

  @GetMapping
  UserPageResponse list(
      @RequestParam(required = false) Role role,
      @RequestParam(required = false) UserStatus status,
      @RequestParam(defaultValue = "0") int page,
      @RequestParam(defaultValue = "20") int size) {
    return service.list(role, status, page, size);
  }

  @PatchMapping("/{id}/status")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void changeStatus(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable UUID id,
      @Valid @RequestBody UserStatusRequest request) {
    service.changeStatus(UUID.fromString(jwt.getSubject()), id, request.status());
  }
}
