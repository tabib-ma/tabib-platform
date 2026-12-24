package com.teleconsult.auth.account.service;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import com.teleconsult.platform.outbox.OutboxEventPublisher;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Inscription d'un compte PATIENT ou DOCTOR (politique mot de passe, unicite de l'email). */
@Service
public class RegistrationService {

  private static final int MIN_PASSWORD_LENGTH = 12;

  /** Limite de BCrypt : au-delà, l'encodeur lève une exception. */
  private static final int MAX_PASSWORD_BYTES = 72;

  private final UserAccountRepository repository;
  private final PasswordEncoder passwordEncoder;
  private final PhoneCipher phoneCipher;
  private final OutboxEventPublisher events;
  private final UserEventMapper eventMapper;

  public RegistrationService(
      UserAccountRepository repository,
      PasswordEncoder passwordEncoder,
      PhoneCipher phoneCipher,
      OutboxEventPublisher events,
      UserEventMapper eventMapper) {
    this.repository = repository;
    this.passwordEncoder = passwordEncoder;
    this.phoneCipher = phoneCipher;
    this.events = events;
    this.eventMapper = eventMapper;
  }

  /** Crée le compte et publie USER_REGISTERED dans la même transaction. */
  @Transactional
  public UserProfileResponse register(
      String email, String password, String firstName, String lastName, String phone, String role) {
    if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
      throw new AuthException(AuthErrorCode.WEAK_PASSWORD, "Mot de passe trop court.");
    }
    if (password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
      throw new AuthException(AuthErrorCode.WEAK_PASSWORD, "Mot de passe trop long.");
    }
    String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
    if (repository.existsByEmail(normalizedEmail)) {
      throw new AuthException(AuthErrorCode.EMAIL_TAKEN, "Email deja inscrit.");
    }
    UserAccount user =
        UserAccount.create(
            normalizedEmail,
            passwordEncoder.encode(password),
            firstName.trim(),
            lastName.trim(),
            phoneCipher.encrypt(phone),
            Role.valueOf(role));
    try {
      repository.saveAndFlush(user);
    } catch (DataIntegrityViolationException ex) {
      // Deux inscriptions simultanées : la contrainte unique de la base tranche.
      throw new AuthException(AuthErrorCode.EMAIL_TAKEN, "Email deja inscrit.");
    }
    events.publish(eventMapper, user);
    return UserProfileResponse.from(user);
  }
}
