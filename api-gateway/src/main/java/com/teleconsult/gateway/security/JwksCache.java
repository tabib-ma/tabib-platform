package com.teleconsult.gateway.security;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKMatcher;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.security.interfaces.RSAPublicKey;
import java.text.ParseException;
import java.time.Duration;
import java.time.Instant;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Cache réactif JWKS (TTL, rotation kid). Contrat : contracts/http/auth/jwks.schema.json. */
public class JwksCache {
  private final WebClient webClient = WebClient.create();
  private final URI jwkSetUri;
  private final Duration ttl;
  private volatile CachedKeySet cached;

  public JwksCache(URI jwkSetUri, Duration ttl) {
    this.jwkSetUri = jwkSetUri;
    this.ttl = ttl;
  }

  public Mono<RSAPublicKey> keyFor(String keyId) {
    if (keyId == null || keyId.isBlank()) {
      return Mono.error(new IllegalStateException("Identifiant de clé absent"));
    }
    return select(new JWKMatcher.Builder().keyID(keyId).build())
        .ofType(RSAKey.class)
        .next()
        .switchIfEmpty(Mono.error(new IllegalStateException("Clé publique introuvable")))
        .map(JwksCache::toPublicKey);
  }

  public Flux<JWK> selectKeys(SignedJWT signedJwt) {
    String keyId = signedJwt.getHeader().getKeyID();
    var matcher =
        keyId != null && !keyId.isBlank()
            ? new JWKMatcher.Builder().keyID(keyId).build()
            : JWKMatcher.forJWSHeader(signedJwt.getHeader());
    return select(matcher);
  }

  public Mono<Void> refresh() {
    return loadKeySet().then();
  }

  private Flux<JWK> select(JWKMatcher matcher) {
    var selector = new JWKSelector(matcher);
    CachedKeySet current = cached;
    if (current != null && Instant.now().isBefore(current.expiresAt())) {
      var matches = selector.select(current.keySet());
      if (!matches.isEmpty()) return Flux.fromIterable(matches);
    }
    return loadKeySet().flatMapIterable(selector::select);
  }

  private Mono<JWKSet> loadKeySet() {
    var raw = webClient.get().uri(jwkSetUri).retrieve().bodyToMono(String.class);
    return raw.timeout(Duration.ofSeconds(5))
        .map(JwksCache::parse)
        .doOnNext(keySet -> cached = new CachedKeySet(keySet, Instant.now().plus(ttl)));
  }

  private static JWKSet parse(String rawPayload) {
    if (rawPayload == null || rawPayload.isBlank()) throw new IllegalStateException("JWKS vide");
    try {
      JWKSet parsed = JWKSet.parse(rawPayload);
      if (parsed.getKeys().isEmpty() || parsed.containsNonPublicKeys())
        throw new IllegalStateException("JWKS vide ou clé privée interdite");
      return parsed;
    } catch (ParseException exception) {
      throw new IllegalStateException("JWKS invalide", exception);
    }
  }

  private static RSAPublicKey toPublicKey(RSAKey rsaKey) {
    try {
      return rsaKey.toRSAPublicKey();
    } catch (JOSEException exception) {
      throw new IllegalStateException("Clé RSA invalide", exception);
    }
  }

  private record CachedKeySet(JWKSet keySet, Instant expiresAt) {}
}
