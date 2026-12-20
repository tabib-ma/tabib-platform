# auth-service

Identité, jetons et MFA. Style **en couches**, organisé par fonctionnalité (ADR-03) : la logique est surtout
technique (hachage, signature, TOTP), un hexagone n'apporterait rien.
Contrats : `contracts/openapi/auth-service.yaml`, `contracts/http/auth/`, `contracts/events/user-event.schema.json`,
`contracts/errors/auth-errors.json`.

## Packages

```
com.teleconsult.auth
├── account   web: AccountController, AdminUserController · service: RegistrationService, UserAdminService
│             repository: UserRepository · model: User, Role, AccountStatus
├── login     web: SessionController · service: LoginService, LoginAttemptGuard, RefreshTokenService
│             repository: RefreshTokenRepository, LoginAttemptRepository · model: RefreshToken, LoginAttempt
├── mfa       web: MfaController · service: MfaEnrollmentService, SecondFactorVerifier, TotpVerifier, RecoveryCodeVerifier
│             repository: MfaSecretRepository, RecoveryCodeRepository · model: MfaSecret, RecoveryCode
├── keys      web: JwksController · service: JwtIssuer, SigningKeyService, KeyRotationJob, MfaTokenService
│             repository: SigningKeyRepository · model: SigningKey, KeyState
├── events    UserEventMapper (EventMapper du starter)
└── shared    AuthErrorCode, AuthException, SecretCipher, OpenBaoTransitCipher, PasswordPolicy
```

## Diagramme de classes

```mermaid
classDiagram
  class User {
    <<entity>>
    +UUID id
    +String email
    +String passwordHash
    +String firstName
    +String lastName
    +String phoneCiphertext
    +Set~Role~ roles
    +AccountStatus status
    +boolean mfaEnabled
    +long version
    +disable()
    +enable()
    +requiresMfa() boolean
  }
  class AccountStatus {
    <<enumeration>>
    ACTIVE
    DISABLED
  }
  class RefreshToken {
    <<entity>>
    +UUID id
    +UUID familyId
    +UUID userId
    +String tokenHash
    +Instant expiresAt
    +boolean revoked
  }
  class SigningKey {
    <<entity>>
    +String kid
    +KeyState state
    +String publicKeyPem
    +String privateKeyCiphertext
    +Instant activatedAt
  }
  class KeyState {
    <<enumeration>>
    ACTIVE
    VERIFY_ONLY
    RETIRED
    +next() KeyState
  }
  class RegistrationService {
    +register(RegisterRequest request) UserProfile
  }
  class PasswordPolicy {
    +check(String password)
  }
  class LoginService {
    +login(LoginRequest request) LoginResponse
    +verifyMfa(MfaVerifyRequest request) TokenResponse
  }
  class LoginAttemptGuard {
    +checkNotLocked(String email)
    +recordFailure(String email)
    +reset(String email)
  }
  class SecondFactorVerifier {
    <<interface>>
    +supports(MfaVerifyRequest request) boolean
    +verify(User user, MfaVerifyRequest request) boolean
  }
  class TotpVerifier
  class RecoveryCodeVerifier
  class RefreshTokenService {
    +issue(User user) String
    +rotate(String refreshToken) TokenPair
    +revokeFamily(UUID familyId)
  }
  class JwtIssuer {
    +accessToken(User user, boolean mfa) String
  }
  class MfaTokenService {
    +issue(User user) String
    +consume(String mfaToken) UUID
  }
  class SigningKeyService {
    +activeKey() SigningKey
    +publishedKeys() Jwks
  }
  class KeyRotationJob {
    +rotate()
  }
  class MfaEnrollmentService {
    +setup(UUID userId) MfaSetupResponse
    +confirm(UUID userId, MfaConfirmRequest request) MfaConfirmResponse
  }
  class SecretCipher {
    <<interface>>
    +encrypt(String plain) String
    +decrypt(String cipher) String
  }
  class OpenBaoTransitCipher
  class LoginResponse {
    <<sealed interface>>
  }
  class TokenResponse {
    <<record>>
    +String accessToken
    +String tokenType
    +int expiresIn
  }
  class MfaChallenge {
    <<record>>
    +boolean mfaRequired
    +String mfaToken
  }
  class UserEventMapper
  class OutboxEventPublisher

  User --> AccountStatus
  SigningKey --> KeyState
  RegistrationService --> PasswordPolicy
  RegistrationService --> OutboxEventPublisher : USER_REGISTERED
  RegistrationService --> UserEventMapper
  LoginService --> LoginAttemptGuard
  LoginService --> SecondFactorVerifier
  LoginService --> JwtIssuer
  LoginService --> RefreshTokenService
  LoginService --> MfaTokenService
  TotpVerifier ..|> SecondFactorVerifier
  RecoveryCodeVerifier ..|> SecondFactorVerifier
  TotpVerifier --> SecretCipher
  MfaEnrollmentService --> SecretCipher
  OpenBaoTransitCipher ..|> SecretCipher
  JwtIssuer --> SigningKeyService
  KeyRotationJob --> SigningKeyService
  TokenResponse ..|> LoginResponse
  MfaChallenge ..|> LoginResponse
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Strategy | `SecondFactorVerifier` : `TotpVerifier`, `RecoveryCodeVerifier` | `LoginService` choisit le vérificateur qui `supports()` la requête ; ajouter WebAuthn plus tard = une classe de plus |
| State | `KeyState.next()` : ACTIVE → VERIFY_ONLY → RETIRED | Une clé ne revient jamais en arrière ; la rotation ne fait qu'appeler `next()` |
| Factory Method | `JwtIssuer.accessToken()`, `MfaTokenService.issue()` | Un seul endroit construit les claims du contrat `jwt-claims.schema.json` |
| Proxy / Adapter | `OpenBaoTransitCipher` derrière `SecretCipher` | Le secret TOTP et le téléphone sont chiffrés par OpenBao ; les tests utilisent un faux chiffreur |
| Sealed type | `LoginResponse` = `TokenResponse` ou `MfaChallenge` | Miroir exact du `oneOf` du contrat ; le compilateur force à traiter les deux cas |

## Règles

- Même message (`AUTH_INVALID_CREDENTIALS`) pour email inconnu, mauvais mot de passe ou compte désactivé ; BCrypt est calculé même si l'utilisateur n'existe pas (temps constant).
- Le refresh token n'existe qu'en cookie et en base sous forme de hash ; réutiliser un ancien jeton révoque toute la famille (`AUTH_REFRESH_REUSED`).
- La clé privée de signature n'est jamais en clair en base ni dans un log ; `Jwks` ne contient que `n` et `e`.
- `requiresMfa()` est vrai pour DOCTOR et ADMIN : sans MFA confirmée, leur jeton porte `mfa=false` et les routes sensibles répondent `COMMON_MFA_REQUIRED`.
