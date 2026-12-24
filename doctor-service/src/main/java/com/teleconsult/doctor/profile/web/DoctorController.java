package com.teleconsult.doctor.profile.web;

import com.teleconsult.doctor.profile.query.DoctorCatalogService;
import com.teleconsult.doctor.profile.query.DoctorPageResponse;
import com.teleconsult.doctor.profile.query.DoctorProfileResponse;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Recherche publique des medecins et consultation d'une fiche. */
@RestController
public class DoctorController {

  private final DoctorCatalogService catalogService;

  public DoctorController(DoctorCatalogService catalogService) {
    this.catalogService = catalogService;
  }

  @GetMapping("/api/doctors")
  public DoctorPageResponse search(
      @RequestParam(name = "specialty", required = false) String specialty,
      @RequestParam(name = "page", defaultValue = "0") int page,
      @RequestParam(name = "size", defaultValue = "20") int size) {
    return catalogService.search(specialty, page, size);
  }

  @GetMapping("/api/doctors/{id}")
  public DoctorProfileResponse get(@PathVariable UUID id) {
    return catalogService.profile(id);
  }
}
