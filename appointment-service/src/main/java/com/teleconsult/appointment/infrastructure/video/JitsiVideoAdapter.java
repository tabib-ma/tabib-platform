package com.teleconsult.appointment.infrastructure.video;

import com.teleconsult.appointment.domain.port.VideoRoomPort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/** Adaptateur video Jitsi : l'URL de la salle est le domaine configure suivi du nom de salle. */
@Component
class JitsiVideoAdapter implements VideoRoomPort {

  private final String baseUrl;

  JitsiVideoAdapter(@Value("${tabib.video.base-url:https://meet.jit.si/}") String baseUrl) {
    this.baseUrl = baseUrl;
  }

  @Override
  public String roomUrl(String roomName) {
    return baseUrl + roomName;
  }
}
