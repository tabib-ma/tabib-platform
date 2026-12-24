package com.teleconsult.notification.domain.model;

/** Email prêt à partir ; jamais enregistré ni journalisé. */
public record RenderedEmail(String subject, String html) {}
