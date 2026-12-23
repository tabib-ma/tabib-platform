package com.teleconsult.auth.account.service;

import com.teleconsult.auth.config.AuthProperties;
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
import org.springframework.stereotype.Component;

/**
 * Chiffre le telephone au repos (AES-GCM) avec la cle TABIB_SECURITY_PHONEKEY (32 octets en
 * base64). Sans cle configuree, une cle temporaire est creee : les numeros enregistres seront
 * illisibles apres un redemarrage.
 */
@Component
public class PhoneCipher {

  private static final Logger LOG = LoggerFactory.getLogger(PhoneCipher.class);

  private static final int IV_LENGTH = 12;
  private static final int TAG_BITS = 128;
  private static final SecureRandom RANDOM = new SecureRandom();

  private final SecretKey key;

  public PhoneCipher(AuthProperties properties) {
    String configured = properties.phoneKey();
    if (configured == null || configured.isBlank()) {
      LOG.warn("tabib.security.phone-key absente : cle temporaire pour les telephones");
      this.key = generateKey();
    } else {
      this.key = new SecretKeySpec(Base64.getDecoder().decode(configured), "AES");
    }
  }

  /** Renvoie le telephone chiffre (iv + texte chiffre, en base64), ou null si absent. */
  public String encrypt(String phone) {
    if (phone == null || phone.isBlank()) {
      return null;
    }
    try {
      byte[] iv = new byte[IV_LENGTH];
      RANDOM.nextBytes(iv);
      Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
      cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
      byte[] cipherText = cipher.doFinal(phone.getBytes(StandardCharsets.UTF_8));
      byte[] combined = new byte[iv.length + cipherText.length];
      System.arraycopy(iv, 0, combined, 0, iv.length);
      System.arraycopy(cipherText, 0, combined, iv.length, cipherText.length);
      return Base64.getEncoder().encodeToString(combined);
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Chiffrement du telephone impossible.", ex);
    }
  }

  private static SecretKey generateKey() {
    try {
      KeyGenerator generator = KeyGenerator.getInstance("AES");
      generator.init(256);
      return generator.generateKey();
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Generation de cle AES impossible.", ex);
    }
  }
}
