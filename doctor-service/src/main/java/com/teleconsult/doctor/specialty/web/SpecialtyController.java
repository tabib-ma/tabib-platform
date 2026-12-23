package com.teleconsult.doctor.specialty.web;

import com.teleconsult.doctor.specialty.service.SpecialtyQueryService;
import com.teleconsult.doctor.specialty.service.SpecialtyResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Referentiel public des specialites. */
@RestController
public class SpecialtyController {

  private final SpecialtyQueryService specialtyQueryService;

  public SpecialtyController(SpecialtyQueryService specialtyQueryService) {
    this.specialtyQueryService = specialtyQueryService;
  }

  @GetMapping("/api/specialties")
  public List<SpecialtyResponse> list() {
    return specialtyQueryService.listActive();
  }
}
