package com.teleconsult.platform.security;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Propriétés JWT et MFA. Contrat : contracts/http/auth/jwt-claims.schema.json. */
@ConfigurationProperties(prefix = "tabib.security")
public record PlatformSecurityProperties(
    @DefaultValue("true") boolean mfaRequired,
    @DefaultValue("https://tabib.ma/auth") String issuer,
    @DefaultValue("tabib-api") String audience,
    @DefaultValue("5m") Duration jwksCacheTtl) {}
