package com.teleconsult.assistant.infrastructure.web;

import com.teleconsult.assistant.application.command.OrientPatientHandler;
import com.teleconsult.platform.security.CurrentUser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contrats : contracts/openapi/assistant-service.yaml, contracts/http/assistant/. */
@RestController
@RequestMapping("/api/assistant")
public class AssistantController {

  private final OrientPatientHandler handler;

  public AssistantController(OrientPatientHandler handler) {
    this.handler = handler;
  }

  @PostMapping("/orientation")
  public OrientationResponse orient(CurrentUser user, @RequestBody OrientationRequest request) {
    return OrientationResponse.from(handler.handle(user.id(), request.question()));
  }
}
