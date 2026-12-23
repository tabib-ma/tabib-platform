package com.teleconsult.auth.mfa.service;

import com.teleconsult.auth.mfa.model.MfaRecoveryCode;
import com.teleconsult.auth.mfa.repository.MfaRecoveryCodeRepository;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Codes de secours MFA : generation (10, montres une fois), stockage BCrypt, consommation. */
@Service
public class RecoveryCodeService {

  private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
  private static final int COUNT = 10;
  private static final int BLOCK = 4;

  private final MfaRecoveryCodeRepository repository;
  private final PasswordEncoder encoder;
  private final SecureRandom random = new SecureRandom();

  public RecoveryCodeService(MfaRecoveryCodeRepository repository, PasswordEncoder encoder) {
    this.repository = repository;
    this.encoder = encoder;
  }

  @Transactional
  public List<String> regenerate(UUID userId) {
    repository.deleteByUserId(userId);
    List<String> codes = new ArrayList<>();
    for (int i = 0; i < COUNT; i++) {
      String code = randomBlock() + "-" + randomBlock();
      codes.add(code);
      repository.save(new MfaRecoveryCode(UUID.randomUUID(), userId, encoder.encode(code)));
    }
    return codes;
  }

  @Transactional
  public boolean consume(UUID userId, String code) {
    for (MfaRecoveryCode candidate : repository.findByUserIdAndUsedFalse(userId)) {
      if (encoder.matches(code, candidate.codeHash())) {
        candidate.markUsed();
        return true;
      }
    }
    return false;
  }

  private String randomBlock() {
    StringBuilder block = new StringBuilder(BLOCK);
    for (int i = 0; i < BLOCK; i++) {
      block.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
    }
    return block.toString();
  }
}
