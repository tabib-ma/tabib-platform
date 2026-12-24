package com.teleconsult.doctor.profile.web;

import com.teleconsult.doctor.profile.command.DoctorVerificationService;
import com.teleconsult.doctor.profile.model.VerificationStatus;
import com.teleconsult.doctor.profile.query.DoctorMeResponse;
import com.teleconsult.doctor.profile.query.DoctorVerificationPageResponse;
import com.teleconsult.doctor.profile.query.DoctorVerificationQueryService;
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
 * Verification des medecins par l'administration (MFA requise). Contrats :
 * contracts/http/doctor/verification-request.schema.json,
 * contracts/http/doctor/doctor-me.schema.json,
 * contracts/http/doctor/doctor-verification-page.schema.json.
 */
@RestController
class DoctorVerificationController {

  private final DoctorVerificationService service;
  private final DoctorVerificationQueryService queryService;

  DoctorVerificationController(
      DoctorVerificationService service, DoctorVerificationQueryService queryService) {
    this.service = service;
    this.queryService = queryService;
  }

  @GetMapping("/api/admin/doctors")
  @RequireMfa
  DoctorVerificationPageResponse list(
      @RequestParam(name = "status", required = false) VerificationStatus status,
      @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
      @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
    return queryService.list(status, page, size);
  }

  @PatchMapping("/api/admin/doctors/{id}/verification")
  @RequireMfa
  DoctorMeResponse verify(@PathVariable UUID id, @Valid @RequestBody VerificationRequest request) {
    return service.verify(id, request.status(), request.comment());
  }
}
