package com.teleconsult.auth.account.web;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserStatus;
import com.teleconsult.auth.account.service.AccountAdminService;
import com.teleconsult.auth.account.service.UserProfileResponse;
import com.teleconsult.platform.security.CurrentUser;
import com.teleconsult.platform.security.RequireMfa;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administration des comptes (ADMIN, mfa=true). Contrats : contracts/openapi/auth-service.yaml,
 * contracts/http/auth/user-page.schema.json, contracts/http/auth/user-status-request.schema.json,
 * contracts/http/auth/user-profile.schema.json.
 */
@RestController
@RequireMfa
public class AdminUserController {

  private final AccountAdminService service;

  public AdminUserController(AccountAdminService service) {
    this.service = service;
  }

  @GetMapping("/api/admin/users")
  public UserPage list(
      @RequestParam(required = false) Role role,
      @RequestParam(required = false) UserStatus status,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    var users = service.list(role, status, page, size);
    return new UserPage(users.getContent(), page, size, users.getTotalElements());
  }

  @PatchMapping("/api/admin/users/{id}/status")
  public UserProfileResponse changeStatus(
      CurrentUser admin, @PathVariable UUID id, @Valid @RequestBody UserStatusRequest request) {
    return service.changeStatus(admin.id(), id, UserStatus.valueOf(request.status()));
  }
}
