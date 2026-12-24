package com.teleconsult.doctor.specialty.web;

import com.teleconsult.doctor.specialty.command.SpecialtyAdminService;
import com.teleconsult.doctor.specialty.service.SpecialtyResponse;
import com.teleconsult.platform.security.RequireMfa;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Administration des specialites (MFA requise). Contrats :
 * contracts/http/doctor/specialty-request.schema.json, contracts/http/doctor/specialty.schema.json.
 */
@RestController
@RequestMapping("/api/admin/specialties")
@RequireMfa
class SpecialtyAdminController {

  private final SpecialtyAdminService service;

  SpecialtyAdminController(SpecialtyAdminService service) {
    this.service = service;
  }

  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  SpecialtyResponse create(@Valid @RequestBody SpecialtyRequest request) {
    return service.create(request.code(), request.name(), request.activeOrDefault());
  }

  @PutMapping("/{code}")
  SpecialtyResponse update(
      @PathVariable String code, @Valid @RequestBody SpecialtyRequest request) {
    return service.update(code, request.name(), request.activeOrDefault());
  }

  @DeleteMapping("/{code}")
  @ResponseStatus(HttpStatus.NO_CONTENT)
  void delete(@PathVariable String code) {
    service.delete(code);
  }
}
