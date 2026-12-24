package com.teleconsult.platform.security;

import com.nimbusds.jose.KeySourceException;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import java.net.URI;
import java.text.ParseException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.web.client.RestClient;

/** Cache JWKS paresseux (TTL ou kid inconnu). Contrat : contracts/http/auth/jwks.schema.json. */
public class JwksCache implements JWKSource<SecurityContext> {
  private final Supplier<String> fetcher;
  private final Duration ttl;
  private final Clock clock;
  private volatile CachedSet cached;

  public JwksCache(URI jwkSetUri, Duration ttl) {
    this(
        () -> RestClient.create().get().uri(jwkSetUri).retrieve().body(String.class),
        ttl,
        Clock.systemUTC());
  }

  public JwksCache(Supplier<String> fetcher, Duration ttl, Clock clock) {
    this.fetcher = fetcher;
    this.ttl = ttl;
    this.clock = clock;
  }

  @Override
  public List<JWK> get(JWKSelector selector, SecurityContext ctx) throws KeySourceException {
    CachedSet cur = cached;
    if (cur != null && clock.instant().isBefore(cur.expiresAt())) {
      List<JWK> found = selector.select(cur.set());
      if (!found.isEmpty()) return found;
    }
    return selector.select(refresh());
  }

  private synchronized JWKSet refresh() throws KeySourceException {
    try {
      String raw = fetcher.get();
      if (raw == null || raw.isBlank()) throw new KeySourceException("JWKS vide");
      JWKSet parsed = JWKSet.parse(raw);
      if (parsed.containsNonPublicKeys()) throw new KeySourceException("Clé privée interdite");
      cached = new CachedSet(parsed, clock.instant().plus(ttl));
      return parsed;
    } catch (ParseException | RuntimeException ex) {
      throw new KeySourceException("Échec de chargement du JWKS", ex);
    }
  }

  private record CachedSet(JWKSet set, Instant expiresAt) {}
}
