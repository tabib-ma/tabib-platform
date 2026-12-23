package com.teleconsult.doctor.specialty.web;

import com.teleconsult.doctor.specialty.command.SpecialtyAdminService;
import com.teleconsult.doctor.specialty.service.SpecialtyResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Administration des specialites : creation et mise a jour, reservees aux administrateurs. */
@RestController
@RequestMapping("/api/admin/specialties")
class SpecialtyAdminController {

  private final SpecialtyAdminService service;

  SpecialtyAdminController(SpecialtyAdminService service) {
    this.service = service;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  SpecialtyResponse create(
      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SpecialtyRequest request) {
    requireAdmin(jwt);
    return service.create(request.code(), request.name(), request.activeOrDefault());
  }

  @PutMapping("/{code}")
  SpecialtyResponse update(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String code,
      @Valid @RequestBody SpecialtyRequest request) {
    requireAdmin(jwt);
    return service.update(code, request.name(), request.activeOrDefault());
  }

  private static void requireAdmin(Jwt jwt) {
    List<String> roles = jwt.getClaimAsStringList("roles");
    if (roles == null || !roles.contains("ADMIN")) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Acces reserve aux administrateurs.");
    }
  }
}
