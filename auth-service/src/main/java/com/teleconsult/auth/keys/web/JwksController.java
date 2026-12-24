package com.teleconsult.auth.keys.web;

import com.teleconsult.auth.keys.service.SigningKeyService;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Expose les cles publiques de signature (JWKS) pour la passerelle et les services. */
@RestController
public class JwksController {

  private final SigningKeyService signingKeyService;

  public JwksController(SigningKeyService signingKeyService) {
    this.signingKeyService = signingKeyService;
  }

  @GetMapping("/.well-known/jwks.json")
  public Map<String, Object> jwks() {
    return signingKeyService.publicJwks();
  }
}
