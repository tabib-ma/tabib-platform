package com.teleconsult.auth.keys.service;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;
import com.teleconsult.auth.keys.model.SigningKey;
import com.teleconsult.auth.keys.model.SigningKeyStatus;
import com.teleconsult.auth.keys.repository.SigningKeyRepository;
import jakarta.annotation.PostConstruct;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Gere les cles RSA de signature : garantit une cle ACTIVE au demarrage, fournit la source JWK pour
 * signer les JWT et expose la partie publique (JWKS). Signature RS256 (ADR-19).
 */
@Service
public class SigningKeyService {

  private final SigningKeyRepository repository;

  public SigningKeyService(SigningKeyRepository repository) {
    this.repository = repository;
  }

  /** Genere une premiere cle ACTIVE si aucune n'existe encore. */
  @PostConstruct
  @Transactional
  public void ensureActiveKey() {
    if (repository.findFirstByStatus(SigningKeyStatus.ACTIVE).isPresent()) {
      return;
    }
    KeyPair pair = generateRsaKeyPair();
    String kid = UUID.randomUUID().toString();
    String publicPem = encode("PUBLIC KEY", pair.getPublic().getEncoded());
    String privatePem = encode("PRIVATE KEY", pair.getPrivate().getEncoded());
    repository.save(SigningKey.active(kid, publicPem, privatePem));
  }

  /** Identifiant de la cle active, utilise comme en-tete kid des JWT emis. */
  @Transactional(readOnly = true)
  public String activeKid() {
    return activeKey().kid();
  }

  /** Source JWK (avec partie privee) pour l'encodeur de JWT. */
  @Transactional(readOnly = true)
  public JWKSource<SecurityContext> jwkSource() {
    return new ImmutableJWKSet<>(new JWKSet(allSigningKeys()));
  }

  /** Representation publique des cles (ACTIVE + VERIFY_ONLY) pour /.well-known/jwks.json. */
  @Transactional(readOnly = true)
  public Map<String, Object> publicJwks() {
    return new JWKSet(allSigningKeys()).toPublicJWKSet().toJSONObject();
  }

  private List<JWK> allSigningKeys() {
    List<SigningKeyStatus> wanted = List.of(SigningKeyStatus.ACTIVE, SigningKeyStatus.VERIFY_ONLY);
    List<JWK> keys = new ArrayList<>();
    for (SigningKey key : repository.findByStatusIn(wanted)) {
      keys.add(toRsaKey(key));
    }
    return keys;
  }

  private SigningKey activeKey() {
    return repository
        .findFirstByStatus(SigningKeyStatus.ACTIVE)
        .orElseThrow(() -> new IllegalStateException("Aucune cle de signature active."));
  }

  private RSAKey toRsaKey(SigningKey key) {
    try {
      KeyFactory factory = KeyFactory.getInstance("RSA");
      X509EncodedKeySpec publicSpec = new X509EncodedKeySpec(decode(key.publicPem()));
      PKCS8EncodedKeySpec privateSpec = new PKCS8EncodedKeySpec(decode(key.privatePem()));
      RSAPublicKey publicKey = (RSAPublicKey) factory.generatePublic(publicSpec);
      RSAPrivateKey privateKey = (RSAPrivateKey) factory.generatePrivate(privateSpec);
      return new RSAKey.Builder(publicKey)
          .privateKey(privateKey)
          .keyID(key.kid())
          .keyUse(KeyUse.SIGNATURE)
          .algorithm(JWSAlgorithm.RS256)
          .build();
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Cle de signature illisible.", ex);
    }
  }

  private static KeyPair generateRsaKeyPair() {
    try {
      KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
      generator.initialize(2048);
      return generator.generateKeyPair();
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Generation de cle RSA impossible.", ex);
    }
  }

  private static String encode(String label, byte[] der) {
    String body = Base64.getMimeEncoder(64, "\n".getBytes()).encodeToString(der);
    return "-----BEGIN " + label + "-----\n" + body + "\n-----END " + label + "-----\n";
  }

  private static byte[] decode(String pem) {
    String base64 = pem.replaceAll("-----[A-Z ]+-----", "").replaceAll("\\s", "");
    return Base64.getDecoder().decode(base64);
  }
}
