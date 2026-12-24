package com.teleconsult.appointment.infrastructure.persistence;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Chiffre les motifs (données de santé) au repos, en AES-GCM. Clé : TABIB_APPOINTMENT_REASONKEY, 32
 * octets en base64. Sans clé, une clé temporaire est créée : motifs illisibles après redémarrage.
 */
@Component
@Converter
class ReasonCipher implements AttributeConverter<String, String> {

  private static final Logger LOG = LoggerFactory.getLogger(ReasonCipher.class);
  private static final String ALGORITHM = "AES/GCM/NoPadding";
  private static final int IV_LENGTH = 12;
  private static final int TAG_BITS = 128;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final SecretKey key;

  ReasonCipher(@Value("${tabib.appointment.reason-key:}") String configured) {
    if (configured.isBlank()) {
      LOG.warn("tabib.appointment.reason-key absente : clé temporaire pour les motifs");
      this.key = temporaryKey();
    } else {
      this.key = new SecretKeySpec(Base64.getDecoder().decode(configured), "AES");
    }
  }

  @Override
  public String convertToDatabaseColumn(String reason) {
    if (reason == null) {
      return null;
    }
    try {
      byte[] iv = new byte[IV_LENGTH];
      RANDOM.nextBytes(iv);
      Cipher cipher = Cipher.getInstance(ALGORITHM);
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
      byte[] encrypted = cipher.doFinal(reason.getBytes(StandardCharsets.UTF_8));
      byte[] stored =
          ByteBuffer.allocate(IV_LENGTH + encrypted.length).put(iv).put(encrypted).array();
      return Base64.getEncoder().encodeToString(stored);
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Chiffrement du motif impossible", ex);
    }
  }

  /** Un motif chiffré avec une autre clé est rendu vide : le rendez-vous reste utilisable. */
  @Override
  public String convertToEntityAttribute(String stored) {
    if (stored == null) {
      return null;
    }
    try {
      byte[] bytes = Base64.getDecoder().decode(stored);
      Cipher cipher = Cipher.getInstance(ALGORITHM);
      cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, bytes, 0, IV_LENGTH));
      byte[] clear = cipher.doFinal(bytes, IV_LENGTH, bytes.length - IV_LENGTH);
      return new String(clear, StandardCharsets.UTF_8);
    } catch (GeneralSecurityException | IllegalArgumentException ex) {
      LOG.warn("Motif illisible avec la clé actuelle");
      return null;
    }
  }

  private static SecretKey temporaryKey() {
    try {
      KeyGenerator generator = KeyGenerator.getInstance("AES");
      generator.init(256);
      return generator.generateKey();
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Génération de clé AES impossible", ex);
    }
  }
}
