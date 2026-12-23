package com.teleconsult.auth.account.service;

import com.teleconsult.auth.account.model.Role;
import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Inscription d'un compte PATIENT ou DOCTOR (politique mot de passe, unicite de l'email). */
@Service
public class RegistrationService {

  private static final int MIN_PASSWORD_LENGTH = 12;

  private final UserAccountRepository repository;
  private final PasswordEncoder passwordEncoder;
  private final PhoneCipher phoneCipher;

  public RegistrationService(
      UserAccountRepository repository, PasswordEncoder passwordEncoder, PhoneCipher phoneCipher) {
    this.repository = repository;
    this.passwordEncoder = passwordEncoder;
    this.phoneCipher = phoneCipher;
  }

  /** Cree le compte et renvoie son profil. */
  @Transactional
  public UserProfileResponse register(
      String email, String password, String firstName, String lastName, String phone, String role) {
    if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
      throw new AuthException(AuthErrorCode.WEAK_PASSWORD, "Mot de passe trop court.");
    }
    String normalizedEmail = email.trim().toLowerCase();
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
    return UserProfileResponse.from(repository.save(user));
  }
}
