package com.teleconsult.appointment.domain.port;

/** Port vers le fournisseur de salle video : construit l'URL de la salle a partir de son nom. */
public interface VideoRoomPort {

  String roomUrl(String roomName);
}
