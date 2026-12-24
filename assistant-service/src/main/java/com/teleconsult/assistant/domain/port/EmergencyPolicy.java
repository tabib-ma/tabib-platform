package com.teleconsult.assistant.domain.port;

/** Detecte une urgence medicale a partir de la question, sans appel a un LLM (safety first). */
public interface EmergencyPolicy {

  boolean isEmergency(String question);
}
