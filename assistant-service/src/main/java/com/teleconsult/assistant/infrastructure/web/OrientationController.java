package com.teleconsult.assistant.infrastructure.web;

import com.teleconsult.assistant.application.command.OrientationHandler;
import com.teleconsult.assistant.application.command.OrientationQuery;
import com.teleconsult.assistant.application.command.OrientationResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Assistant d'orientation : propose une specialite ou alerte en cas d'urgence. */
@RestController
class OrientationController {

  private final OrientationHandler handler;

  OrientationController(OrientationHandler handler) {
    this.handler = handler;
  }

  @PostMapping("/api/assistant/orientation")
  OrientationResponse orient(@Valid @RequestBody OrientationRequest request) {
    return handler.orient(new OrientationQuery(request.question()));
  }
}
