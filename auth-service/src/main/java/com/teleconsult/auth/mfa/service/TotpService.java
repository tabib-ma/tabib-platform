package com.teleconsult.auth.mfa.service;

import java.io.ByteArrayOutputStream;
import java.net.URLEncoder;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;

/** TOTP RFC 6238 (SHA1, 6 chiffres, pas de 30 s) et secret Base32, sans dependance externe. */
@Service
public class TotpService {

  private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
  private static final int PERIOD_SECONDS = 30;

  private final SecureRandom random = new SecureRandom();

  public String generateSecret() {
    byte[] bytes = new byte[20];
    random.nextBytes(bytes);
    return base32Encode(bytes);
  }

  public boolean verify(String base32Secret, String code) {
    if (code == null || !code.matches("\\d{6}")) {
      return false;
    }
    byte[] key = base32Decode(base32Secret);
    long counter = Instant.now().getEpochSecond() / PERIOD_SECONDS;
    for (long window = -1; window <= 1; window++) {
      if (code.equals(generate(key, counter + window))) {
        return true;
      }
    }
    return false;
  }

  public String otpauthUri(String issuer, String accountName, String base32Secret) {
    String encodedIssuer = URLEncoder.encode(issuer, StandardCharsets.UTF_8);
    String label = encodedIssuer + ":" + URLEncoder.encode(accountName, StandardCharsets.UTF_8);
    return "otpauth://totp/"
        + label
        + "?secret="
        + base32Secret
        + "&issuer="
        + encodedIssuer
        + "&algorithm=SHA1&digits=6&period=30";
  }

  private static String generate(byte[] key, long counter) {
    byte[] data = ByteBuffer.allocate(8).putLong(counter).array();
    try {
      Mac mac = Mac.getInstance("HmacSHA1");
      mac.init(new SecretKeySpec(key, "HmacSHA1"));
      byte[] hash = mac.doFinal(data);
      int offset = hash[hash.length - 1] & 0x0F;
      int binary = ((hash[offset] & 0x7F) << 24) | ((hash[offset + 1] & 0xFF) << 16);
      binary |= ((hash[offset + 2] & 0xFF) << 8) | (hash[offset + 3] & 0xFF);
      return String.format("%06d", binary % 1_000_000);
    } catch (GeneralSecurityException cryptoError) {
      throw new IllegalStateException("TOTP indisponible", cryptoError);
    }
  }

  private static String base32Encode(byte[] data) {
    StringBuilder out = new StringBuilder();
    int buffer = 0;
    int bits = 0;
    for (byte value : data) {
      buffer = (buffer << 8) | (value & 0xFF);
      bits += 8;
      while (bits >= 5) {
        bits -= 5;
        out.append(BASE32.charAt((buffer >> bits) & 0x1F));
      }
    }
    if (bits > 0) {
      out.append(BASE32.charAt((buffer << (5 - bits)) & 0x1F));
    }
    return out.toString();
  }

  private static byte[] base32Decode(String secret) {
    String clean = secret.trim().toUpperCase(Locale.ROOT).replace("=", "");
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    int buffer = 0;
    int bits = 0;
    for (int i = 0; i < clean.length(); i++) {
      int value = BASE32.indexOf(clean.charAt(i));
      if (value < 0) {
        continue;
      }
      buffer = (buffer << 5) | value;
      bits += 5;
      if (bits >= 8) {
        bits -= 8;
        out.write((buffer >> bits) & 0xFF);
      }
    }
    return out.toByteArray();
  }
}
