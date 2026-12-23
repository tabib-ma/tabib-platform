package com.teleconsult.auth.mfa.service;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.teleconsult.auth.account.model.UserAccount;
import com.teleconsult.auth.account.repository.UserAccountRepository;
import com.teleconsult.auth.support.AuthErrorCode;
import com.teleconsult.auth.support.AuthException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Base64;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Enrolement MFA : preparation (QR + cle) puis activation avec le premier code TOTP. */
@Service
public class MfaEnrollmentService {

  private static final String ISSUER = "Tabib";

  private final UserAccountRepository users;
  private final TotpService totp;
  private final RecoveryCodeService recoveryCodes;

  public MfaEnrollmentService(
      UserAccountRepository users, TotpService totp, RecoveryCodeService recoveryCodes) {
    this.users = users;
    this.totp = totp;
    this.recoveryCodes = recoveryCodes;
  }

  @Transactional
  public MfaSetupResponse setup(UUID userId) {
    UserAccount user = load(userId);
    requireNotEnabled(user);
    String secret = totp.generateSecret();
    user.startMfaSetup(secret);
    String uri = totp.otpauthUri(ISSUER, user.email(), secret);
    return new MfaSetupResponse(pngBase64(uri), secret);
  }

  @Transactional
  public MfaConfirmResponse confirm(UUID userId, String code) {
    UserAccount user = load(userId);
    requireNotEnabled(user);
    if (user.mfaSecret() == null || !totp.verify(user.mfaSecret(), code)) {
      throw new AuthException(AuthErrorCode.MFA_INVALID_CODE, "Code invalide.");
    }
    user.enableMfa(user.mfaSecret());
    return new MfaConfirmResponse(recoveryCodes.regenerate(userId));
  }

  private UserAccount load(UUID userId) {
    return users.findById(userId).orElseThrow(MfaEnrollmentService::notFound);
  }

  private static void requireNotEnabled(UserAccount user) {
    if (user.mfaEnabled()) {
      throw new AuthException(AuthErrorCode.MFA_ALREADY_ENABLED, "La MFA est deja activee.");
    }
  }

  private static String pngBase64(String content) {
    try {
      BitMatrix matrix = new QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 240, 240);
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      MatrixToImageWriter.writeToStream(matrix, "PNG", out);
      return Base64.getEncoder().encodeToString(out.toByteArray());
    } catch (WriterException | IOException qrError) {
      throw new IllegalStateException("Generation du QR impossible", qrError);
    }
  }

  private static AuthException notFound() {
    return new AuthException(AuthErrorCode.USER_NOT_FOUND, "Utilisateur introuvable.");
  }
}
