package com.teleconsult.notification.application.command;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Réglages des emails (préfixe tabib.notification) ; le fuseau est absent des événements. */
@ConfigurationProperties(prefix = "tabib.notification")
public record EmailSettings(String appUrl, String timezone, String from, Duration retryDelay) {}
