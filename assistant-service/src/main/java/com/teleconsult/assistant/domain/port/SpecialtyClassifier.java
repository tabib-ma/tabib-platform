package com.teleconsult.assistant.domain.port;

/** Oriente une question vers un code de specialite (jamais un diagnostic). */
public interface SpecialtyClassifier {

  String classify(String question);
}
