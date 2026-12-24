# Prompts d'Oumar, dans l'ordre

Lire d'abord [README.md](README.md). Chaque prompt se colle **en entier** dans une session neuve,
ouverte dans le dossier de travail de la tâche. Les PR visent `dev`.

| Jour | Tâches (en parallèle sur une ligne) |
| --- | --- |
| Mardi | 1. ST-R1 → 2. ST-R2 · ST-R3 → 3. AU-R (N3) → 4. GW-R |
| Mercredi | 5. AP-R1 → 6. AP-03 (N3) → 7. AP-R2 · DO-07 ; relire les tests de DO-06 avant midi |
| Jeudi (avant 18 h) | 8. AS-R1 (N3) · AP-06 → 9. AS-R2 · AU-06 (si le temps le permet) |
| Jeudi (après le gel de 18 h) | 10. E2E-01 (vérification manuelle du parcours si le script n'est pas prêt) |

**Décision du rendu (MFA coupé).** Les contrats marquent certaines routes « mfa=true » (actions ADMIN,
confirmation et refus par le médecin). Pour le rendu, cette exigence est **réglable** :
`tabib.security.mfa-required` vaut `true` par défaut et `false` dans le profil `dev` de `config-repo/`.
Le claim `mfa` reste émis (à `false`) et conforme à `jwt-claims.schema.json`. C'est la tâche ST-R3.

---

## 1. ST-R1 — Outil de conformité, erreurs et corrélation (N1)

Branche : `feat/starter-str1-erreurs-conformite`

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche ST-R1 — Outil de test de conformité aux contrats, gestion des erreurs, identifiant de corrélation.

Lis d'abord : AGENTS.md, docs/design/README.md, docs/design/platform-starter.md (packages errors,
correlation), contracts/README.md, contracts/http/problem-detail.schema.json,
contracts/errors/common-errors.json, platform-starter/ (code existant).

Critères :
1. Un utilitaire de test partagé (module de test réutilisable par tous les services) valide un JSON
   contre n'importe quel schéma de contracts/ en résolvant les $ref relatifs ; message d'échec lisible
   (chemin JSON + règle violée). Testé sur les exemples valid/ et invalid/ existants.
2. GlobalExceptionHandler transforme toute PlatformException (et les exceptions de validation Spring)
   en application/problem+json conforme : type, title, status, code, correlationId ; aucune trace de pile
   ni message interne exposé ; erreur inattendue → 500 COMMON_INTERNAL_ERROR.
3. CorrelationIdFilter reprend X-Correlation-Id ou en crée un (UUID), le renvoie dans la réponse,
   le place dans le MDC des logs.
4. Le tout s'active par l'autoconfiguration du starter (PlatformAutoConfiguration).

Périmètre : platform-starter/. Dépendance autorisée : un validateur JSON Schema 2020-12
(com.networknt:json-schema-validator), en portée test pour l'utilitaire.
Rends le rapport « Agent Dev ».
```

## 2a. ST-R2 — Outbox et consommateur idempotent (N1, intégration obligatoire)

Branche : `feat/starter-str2-outbox`

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tests d'intégration obligatoires (Testcontainers Postgres et Kafka).
Tâche ST-R2 — Outbox transactionnelle, relais Kafka, consommateur idempotent, DLQ.

Lis d'abord : AGENTS.md, docs/design/platform-starter.md (events, outbox, consumer),
contracts/events/envelope.schema.json, contracts/asyncapi/tabib-events.yaml, platform-starter/.

Critères :
1. OutboxEventPublisher enregistre l'événement dans la table outbox dans la transaction appelante ;
   si la transaction échoue, rien n'est publié.
2. KafkaOutboxRelay publie les événements en attente dans l'ordre, avec la clé prévue, puis les marque
   publiés ; un redémarrage ne perd ni ne duplique d'événement publié (au moins une fois, côté consommateur
   l'idempotence règle les doublons).
3. L'enveloppe publiée valide envelope.schema.json (EventEnvelopeFactory : eventId, type, version,
   occurredAt, correlationId).
4. IdempotentEventHandler : un eventId déjà traité est ignoré (table des événements traités, dans la
   même transaction que l'effet).
5. Échec définitif (désérialisation, validation) → DeadLetterRouter vers <topic>.DLQ ; échec temporaire réessayé.
6. Migration Flyway fournie par le starter (ou script documenté que chaque service inclut).

Périmètre : platform-starter/.
Rends le rapport « Agent Dev ».
```

## 2b. ST-R3 — Sécurité commune et exigence MFA réglable (N1, tests de sécurité obligatoires)

Branche : `feat/starter-str3-securite`

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche ST-R3 — Configuration commune du resource server JWT et exigence MFA réglable.

Lis d'abord : AGENTS.md, docs/design/platform-starter.md (security), contracts/http/auth/jwt-claims.schema.json,
contracts/http/auth/jwks.schema.json, contracts/errors/common-errors.json, contracts/openapi/*.yaml
(les routes marquées « mfa=true »).

Critères :
1. Chaque service valide le JWT via le JWKS d'auth-service (JwksCache), vérifie iss, aud, exp.
2. CurrentUser donne l'identifiant (sub) et les rôles du jeton ; l'identité ne vient jamais du corps.
3. Sans jeton → 401 COMMON_UNAUTHORIZED ; rôle insuffisant → 403 COMMON_FORBIDDEN (problem+json).
4. Une annotation ou règle « MFA requise » appliquée aux routes marquées mfa=true :
   si tabib.security.mfa-required=true et claim mfa=false → 403 COMMON_MFA_REQUIRED ;
   si la propriété vaut false, la règle laisse passer.
5. Tests avec des jetons signés par une clé de test : valide, expiré, mauvais émetteur, mauvais rôle,
   mfa=false avec la propriété à true puis à false.

Périmètre : platform-starter/. Hors périmètre : config-repo/ (Oumar ajoute lui-même
tabib.security.mfa-required: false au profil dev).
Rends le rapport « Agent Dev ».
```

## 3. AU-R — Inscription, jetons et connexion (N3)

Branche : `feat/auth-aur-inscription-connexion` · Dépend de : ST-R1, ST-R2, ST-R3.

### 3a. Agent Tests

```text
Rôle : Agent Tests. Applique AGENTS.md. Tu écris UNIQUEMENT des tests. Niveau N3.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AU-R — Inscription, clés de signature, émission des JWT, JWKS, connexion avec verrouillage.

Lis d'abord : AGENTS.md, docs/design/auth-service.md (account/, login/, keys/),
contracts/openapi/auth-service.yaml (/api/auth/register, /api/auth/login, /api/auth/me, /.well-known/jwks.json),
contracts/http/auth/register-request, user-profile, login-request, login-response, token-response,
jwt-claims, jwks (.schema.json), contracts/events/user-event.schema.json, contracts/errors/auth-errors.json,
contracts/errors/common-errors.json, les exemples valid/ et invalid/ de ces schémas.

Écris des tests pour :
1. Inscription valide → 201, corps conforme à user-profile ; événement USER_REGISTERED dans l'outbox,
   même transaction ; aucun mot de passe dans l'événement.
2. Email déjà pris → 409 AUTH_EMAIL_TAKEN ; mot de passe faible → 400 AUTH_WEAK_PASSWORD ;
   corps invalide (chaque contre-exemple de register-request) → 400 COMMON_VALIDATION_FAILED.
3. Idempotency-Key absente sur l'inscription → erreur du contrat ; rejouée → même réponse, un seul compte.
4. Connexion valide → variante « jetons » de login-response, conforme à token-response ;
   claims conformes à jwt-claims (sub, roles, mfa=false, iss, aud, exp, iat, jti).
5. Mauvais mot de passe → 401 AUTH_INVALID_CREDENTIALS, même réponse si l'email n'existe pas.
6. 5 échecs en 15 min → 429 AUTH_ACCOUNT_LOCKED pendant 15 min (horloge injectée).
7. /.well-known/jwks.json conforme à jwks.schema.json ; un jeton émis se vérifie avec la clé publiée.
8. GET /api/auth/me rend le profil de l'utilisateur du jeton.
9. Aucun mot de passe, jeton ou hash dans les logs (capture des logs dans le test).
Tests d'intégration (Testcontainers Postgres) pour 1, 3, 6.
Rends le rapport « Agent Tests ».
```

### 3b. Agent Dev (après relecture et verrou par Oumar)

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N3. Verrou : <sha>. Tests verrouillés : <chemins>.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AU-R — Inscription, jetons et connexion.
Lis les mêmes fichiers que l'Agent Tests, plus les tests verrouillés.
Classes : AccountController, RegisterRequest, UserProfile, RegistrationService, PasswordPolicy, User, Role,
AccountStatus, UserRepository, LoginController, LoginRequest, LoginResponse, LoginService,
LoginAttemptService, LoginAttempt, LoginAttemptRepository, JwksController, Jwks, SigningKeyService,
JwtIssuer (Builder : forUser().withMfa().sign()), SigningKey, KeyState, SigningKeyRepository,
UserEventMapper, AuthErrorCode, AuthException, SecurityConfig.
Mots de passe : hachage Argon2id ou BCrypt (Spring Security). Clé de signature : générée au démarrage
et stockée ; la clé privée n'est jamais journalisée ni exposée.
Hors périmètre : MFA, refresh, administration, OpenBao (secrets lus depuis l'environnement).
Périmètre : auth-service/. Taille max : 300 lignes — si c'est trop, arrête-toi et propose
un découpage (inscription d'un côté, jetons et connexion de l'autre).
Avant de rendre : make qa-fast, make locked-tests LOCK=<sha>, make it (auth-service).
Rends le rapport « Agent Dev ».
```

### 3c. Agent Revue

```text
Rôle : Agent Revue. Applique AGENTS.md. Tu ne modifies AUCUN fichier. Niveau N3.
Tâche AU-R. Lis : docs/workflow/revue.md, docs/design/auth-service.md, l'issue, et les contrats cités
par l'Agent Tests. Diff : git diff origin/dev...HEAD.
Applique toute la grille, volet sécurité (section 5) ligne par ligne : hachage, comparaisons,
messages d'erreur qui ne révèlent pas l'existence d'un compte, verrouillage, clé privée, logs.
Rends le rapport « Agent Revue ».
```

## 4. GW-R — Gateway (N1)

Branche : `feat/gateway-gwr-routes-jwt` · Dépend de : AU-R.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche GW-R — Routes, validation du JWT, rôles, corrélation, CORS.

Lis d'abord : AGENTS.md, docs/design/infrastructure.md (api-gateway), contracts/openapi/*.yaml (chemins),
contracts/http/auth/jwt-claims.schema.json, jwks.schema.json, contracts/errors/common-errors.json.

Critères :
1. Une route par préfixe vers chaque service (lb:// via Eureka).
2. Routes publiques sans jeton : inscription, connexion, JWKS, GET des spécialités, recherche et fiche
   des médecins, créneaux. Toutes les autres exigent un JWT valide (JWKS d'auth-service).
3. Sans jeton → 401 COMMON_UNAUTHORIZED ; route inconnue → 404 COMMON_ROUTE_NOT_FOUND (problem+json).
4. /api/admin/** réservé au rôle ADMIN dès la gateway.
5. X-Correlation-Id repris ou créé et propagé ; en-têtes internes venant du client retirés.
6. CORS autorisé seulement pour l'origine du front (configurable).
Tests : WebTestClient avec des jetons de test.
Périmètre : api-gateway/. Hors périmètre : limitation de débit.
Rends le rapport « Agent Dev ».
```

## 5. AP-R1 — Persistance et projection des horaires (N1)

Branche : `feat/appointment-apr1-persistance-projection` · Dépend de : ST-R2 ; DO-06 pour l'essai réel.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tests d'intégration obligatoires (Testcontainers).
Tâche AP-R1 — Persistance des rendez-vous et projection locale des horaires (ADR-28).

Lis d'abord : AGENTS.md, docs/design/appointment-service.md (persistence, doctor, messaging),
appointment-service/src/main/java/**/domain/ (déjà écrit, ne pas modifier sans raison),
contracts/events/doctor-schedule-snapshot.schema.json, contracts/events/doctor-event.schema.json,
contracts/events/envelope.schema.json.

Extrait ADR-28 : appointment garde une projection locale de l'horaire de chaque médecin, alimentée par
le topic compacté doctor-schedules (dernière valeur par médecin). Aucun appel REST à doctor pour réserver.

Critères :
1. Migration Flyway : rendez-vous, consultation, index unique partiel uq_doctor_slot_active
   (un seul rendez-vous actif par médecin et début de créneau).
2. JpaAppointmentRepositoryAdapter implémente AppointmentRepository ; PersistenceMapper fait
   domaine ↔ entités ; aucune entité JPA ne sort de persistence/.
3. Insertion concurrente sur le même créneau : une seule réussit, l'autre lève une erreur
   traduite en AppointmentException(SLOT_TAKEN).
4. DoctorScheduleProjection consomme doctor-schedules (instantané complet, remplace le précédent),
   et DoctorEventsListener consomme doctor-events (médecin vérifié ou suspendu).
5. ProjectionDoctorAvailabilityAdapter implémente DoctorAvailabilityPort à partir de la projection.
6. Événements rejoués sans effet (IdempotentEventHandler).

Périmètre : appointment-service/ (persistence/, doctor/, messaging/ listeners, config/).
Rends le rapport « Agent Dev ».
```

## 6. AP-03 — Réserver un créneau (N3)

Branche : `feat/appointment-ap03-reservation` · Dépend de : AP-R1, ST-R3.

### 6a. Agent Tests

```text
Rôle : Agent Tests. Applique AGENTS.md. Tu écris UNIQUEMENT des tests. Niveau N3.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AP-03 — Réserver un créneau.

Lis d'abord : AGENTS.md, docs/design/appointment-service.md (application/command/booking, web),
contracts/openapi/appointment-service.yaml (POST /api/appointments),
contracts/http/appointment/book-appointment-request.schema.json, appointment-detail.schema.json,
contracts/events/appointment-event.schema.json, contracts/errors/appointment-errors.json,
contracts/errors/common-errors.json, les exemples valid/ et invalid/ de ces schémas.

Écris des tests pour :
1. Un PATIENT réserve un créneau libre d'un médecin vérifié (projection) avec Idempotency-Key →
   201, statut PENDING, corps conforme à appointment-detail ; APPOINTMENT_CREATED dans l'outbox,
   même transaction, conforme au schéma, sans le motif.
2. Deux réservations simultanées du même créneau → une seule réussit, l'autre 409 APPT_SLOT_TAKEN
   (test d'intégration avec deux threads).
3. Même Idempotency-Key rejouée → même réponse, un seul rendez-vous.
4. Créneau passé → APPT_SLOT_IN_PAST ; créneau hors horaire ou médecin non vérifié → code du contrat ;
   chevauchement avec un autre rendez-vous du patient → code du contrat.
5. Rôle autre que PATIENT → 403 ; patientId toujours pris du jeton, jamais du corps.
6. Chaque contre-exemple de book-appointment-request → 400 COMMON_VALIDATION_FAILED.
7. Le motif est stocké chiffré et n'apparaît dans aucun log.
Rends le rapport « Agent Tests ».
```

### 6b. Agent Dev (après relecture et verrou)

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N3. Verrou : <sha>. Tests verrouillés : <chemins>.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AP-03 — Réserver un créneau.
Lis les mêmes fichiers que l'Agent Tests, plus les tests verrouillés.
Classes : AppointmentController, BookAppointmentRequest, AppointmentDetail, WebMapper,
BookAppointmentCommand, BookAppointmentHandler, BookingRule, BookingRuleChain (Chain of Responsibility),
DoctorAvailableRule, PatientNoOverlapRule, OutboxAppointmentEventPublisher, AppointmentEventMapper,
ReasonCipher, SystemClockAdapter. Utilise Appointment.book(...) du domaine existant.
Périmètre : appointment-service/. Taille max : 300 lignes.
Avant de rendre : make qa-fast, make locked-tests LOCK=<sha>, make it (appointment-service).
Rends le rapport « Agent Dev ».
```

### 6c. Agent Revue

```text
Rôle : Agent Revue. Applique AGENTS.md. Tu ne modifies AUCUN fichier. Niveau N3.
Tâche AP-03. Lis : docs/workflow/revue.md, docs/design/appointment-service.md, l'issue, les contrats cités.
Diff : git diff origin/dev...HEAD.
Toute la grille ; insiste sur la concurrence (contrainte unique, traduction de l'erreur),
la transaction métier + outbox, l'idempotence HTTP, l'identité prise du jeton, le motif chiffré.
Rends le rapport « Agent Revue ».
```

## 7. AP-R2 — Confirmer, refuser, annuler ; lectures (N1)

Branche : `feat/appointment-apr2-transitions-lectures` · Dépend de : AP-03.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AP-R2 — Transitions (confirmer, refuser, annuler) et lectures.

Lis d'abord : AGENTS.md, docs/design/appointment-service.md, contracts/openapi/appointment-service.yaml
(/confirm, /reject, /cancel, /api/appointments/me, /api/appointments/{id},
/api/doctors/{doctorId}/booked-slots), contracts/http/appointment/*.schema.json concernés,
contracts/events/appointment-event.schema.json, contracts/errors/appointment-errors.json.

Critères :
1. Le médecin concerné confirme ou refuse (motif) un rendez-vous PENDING ; un autre médecin → 403 ;
   transition interdite → code du contrat (State du domaine). Règle MFA via ST-R3.
2. Patient ou médecin annule selon la politique d'annulation du domaine ; délai dépassé → code du contrat.
3. Chaque transition écrit son événement (CONFIRMED, REJECTED, CANCELLED) dans l'outbox.
4. /me rend mes rendez-vous paginés (patient ou médecin selon le rôle) ; /{id} seulement pour un participant.
5. booked-slots rend les créneaux occupés d'un médecin sur une période (public), sans donnée patient.
6. Réponses conformes à leurs schémas (tests de conformité).

Classes : ConfirmAppointmentHandler, RejectAppointmentHandler, CancelAppointmentHandler,
GetMyAppointmentsQuery + Handler, GetAppointmentQuery + Handler, GetBookedSlotsQuery + Handler,
AppointmentReadRepository, JpaAppointmentReadAdapter.
Périmètre : appointment-service/.
Rends le rapport « Agent Dev ».
```

## 8a. AS-R1 — Garde-fou d'urgence (N3)

Branche : `feat/assistant-asr1-urgence`

### Agent Tests

```text
Rôle : Agent Tests. Applique AGENTS.md. Tu écris UNIQUEMENT des tests. Niveau N3.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AS-R1 — Détecter l'urgence avant toute IA.

Lis d'abord : AGENTS.md, docs/design/assistant-service.md, docs/workflow/plan-rendu.md §6,
contracts/openapi/assistant-service.yaml, contracts/http/assistant/orientation-request.schema.json,
orientation-response.schema.json, contracts/errors/assistant-errors.json, exemples valid/ et invalid/.

Écris des tests pour :
1. Chaque mot-clé d'urgence d'EmergencyKeywords (douleur thoracique, difficulté à respirer, perte de
   connaissance, saignement abondant, idées suicidaires, paralysie soudaine, convulsions…), avec
   majuscules, accents ou sans accents, déclenche EmergencyAlert : réponse emergency=true,
   emergencyNumber 141, disclaimer exact, conforme au schéma.
2. Dans ce cas, AiAssistantPort n'est JAMAIS appelé (double qui fait échouer le test s'il l'est).
3. Une question banale n'est pas une urgence.
4. Question vide ou trop longue → 400 ASSIST_QUESTION_INVALID.
5. La question n'apparaît dans aucun log.
6. POST /api/assistant/orientation réservé à un utilisateur connecté.
Rends le rapport « Agent Tests ».
```

### Agent Dev (après verrou)

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N3. Verrou : <sha>. Tests verrouillés : <chemins>.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AS-R1 — Garde-fou d'urgence.
Classes : MedicalSafetyPolicy (screen, sanitize), EmergencyKeywords, OrientationOutcome (scellée),
EmergencyAlert, SpecialtySuggestion, Confidence, AiAssistantPort, OrientPatientHandler,
AssistantController, OrientationRequest, OrientationResponse, AssistantErrorCode, AssistantException.
Pour cette tâche, AiAssistantPort n'a pas encore d'adaptateur réel : un bean qui rend ASSIST_UNAVAILABLE suffit.
Périmètre : assistant-service/. Taille max : 300 lignes.
Avant de rendre : make qa-fast, make locked-tests LOCK=<sha>. Rends le rapport « Agent Dev ».
```

### Agent Revue

```text
Rôle : Agent Revue. Applique AGENTS.md. Tu ne modifies AUCUN fichier. Niveau N3.
Tâche AS-R1. Lis : docs/workflow/revue.md, docs/design/assistant-service.md, l'issue, les contrats cités.
Diff : git diff origin/dev...HEAD. Toute la grille ; insiste : l'urgence court-circuite tout,
normalisation des mots-clés, aucune question dans les logs, réponse conforme au oneOf.
Rends le rapport « Agent Revue ».
```

## 8b. AP-06 — Téléconsultation (N1)

Branche : `feat/appointment-ap06-teleconsultation` · Dépend de : AP-R2.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AP-06 — Rejoindre, démarrer et terminer la téléconsultation.

Lis d'abord : AGENTS.md, docs/design/appointment-service.md (Consultation, ConsultationWindow, video),
contracts/openapi/appointment-service.yaml (/consultation/start, /join, /end),
contracts/http/appointment/consultation-join.schema.json (et les autres schémas concernés),
contracts/events/appointment-event.schema.json, contracts/errors/appointment-errors.json.

Critères :
1. JitsiVideoRoomAdapter (VideoRoomPort) construit une URL de salle non devinable à partir de
   l'identifiant du rendez-vous et d'un secret de configuration ; domaine Jitsi configurable.
2. /join rend la salle aux seuls participants, et seulement dans la fenêtre de consultation ;
   sinon code du contrat.
3. Le médecin démarre puis termine ; transitions et événements selon le domaine et le schéma.
4. Réponses conformes aux schémas.
Classes : ConsultationController, StartConsultationHandler, EndConsultationHandler, JitsiVideoRoomAdapter.
Périmètre : appointment-service/.
Rends le rapport « Agent Dev ».
```

## 9a. AS-R2 — Orientation par le LLM (N1)

Branche : `feat/assistant-asr2-orientation-llm` · Dépend de : AS-R1, DO-04.
**Avant de lancer :** choisir le fournisseur, et remplacer `<fournisseur>` ci-dessous.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AS-R2 — Orientation vers une spécialité par le LLM, médecins suggérés.

Lis d'abord : AGENTS.md, docs/design/assistant-service.md, docs/workflow/plan-rendu.md §6,
contracts/http/assistant/orientation-response.schema.json, contracts/http/doctor/doctor-card.schema.json,
contracts/openapi/doctor-service.yaml (GET /api/doctors, GET /api/specialties).

Critères :
1. AnonymizingAiAssistant retire noms propres, emails, téléphones et numéros avant l'appel ;
   testé sur des exemples.
2. SpringAiAssistantAdapter (ChatClient) demande une sortie structurée : code de spécialité,
   confiance (LOW, MEDIUM, HIGH), explication sans diagnostic ; prompt dans PromptTemplates.
3. MedicalSafetyPolicy.sanitize : code absent des spécialités actives → GENERAL_MEDICINE, LOW ;
   formule de diagnostic retirée de l'explication.
4. HttpDoctorSearchAdapter (DoctorSearchPort) appelle GET /api/doctors?specialty=<code>&size=5 via
   Eureka ; la liste finale vient de ce port, jamais du modèle.
5. Délai de 30 s ou erreur du fournisseur → 503 ASSIST_UNAVAILABLE.
6. Réponse conforme à la variante « suggestion » du schéma. Tests sans appel réel au LLM
   (double de ChatClient) ; un test manuel documenté dans le rapport.
7. Clé lue depuis la variable d'environnement TABIB_AI_API_KEY ; jamais dans le code ni config-repo/.
Dépendance autorisée : org.springframework.ai:spring-ai-starter-model-<fournisseur> (version du BOM).
Coupé : cache, métriques, tool calling, journal des orientations.
Périmètre : assistant-service/.
Rends le rapport « Agent Dev ».
```

## 9b. AU-06 — Administration des comptes (N1)

Branche : `feat/auth-au06-administration` · Dépend de : AU-R.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche AU-06 — Administration des comptes.
Lis d'abord : AGENTS.md, docs/design/auth-service.md, contracts/openapi/auth-service.yaml
(/api/admin/users, /api/admin/users/{id}/status), contracts/http/auth/user-page.schema.json,
user-status-request.schema.json, contracts/events/user-event.schema.json, contracts/errors/auth-errors.json.
Critères :
1. Liste paginée des comptes (ADMIN), conforme à user-page.
2. Activer ou désactiver un compte ; se désactiver soi-même → AUTH_CANNOT_DISABLE_SELF ;
   compte inconnu → AUTH_USER_NOT_FOUND ; événement utilisateur publié via l'outbox.
3. Un compte désactivé ne peut plus se connecter.
4. Règle MFA via ST-R3.
Classes : AdminUserController, AccountAdminService, UserPage, UserStatusRequest.
Périmètre : auth-service/. Rends le rapport « Agent Dev ».
```

## 9c. DO-07 — Vérifier un médecin (N1, dans doctor-service : prévenir Aubed)

Branche : `feat/doctor-do07-verification` · Dépend de : DO-02, ST-R2.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche DO-07 — Valider ou refuser un médecin.
Lis d'abord : AGENTS.md, docs/design/doctor-service.md (VerifyDoctorHandler, VerificationStatus),
contracts/openapi/doctor-service.yaml (/api/admin/doctors/{id}/verification),
contracts/http/doctor/verification-request.schema.json, contracts/events/doctor-event.schema.json,
contracts/errors/doctor-errors.json.
Critères :
1. ADMIN valide ou refuse un médecin PENDING ; transition interdite → 409 DOC_ILLEGAL_VERIFICATION.
2. Événement médecin publié via l'outbox ; un médecin validé publie aussi son instantané d'horaire (DO-06).
3. Seuls les médecins VERIFIED apparaissent dans la recherche.
Classes : AdminDoctorController, VerificationRequest, VerifyDoctorHandler, DoctorEventMapper.
Périmètre : doctor-service/. Rends le rapport « Agent Dev ».
```

## 10. E2E-01 — Parcours complet (N1, jeudi après le gel)

Branche : `test/appointment-e2e01-parcours`

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche E2E-01 — Test du parcours complet sur la plateforme démarrée.
Lis d'abord : AGENTS.md, docs/workflow/plan-rendu.md §1, contracts/openapi/*.yaml, Makefile, docker-compose.yml.
Critères : un script (make e2e) qui, sur make up, déroule par la gateway :
inscription patient et médecin → validation du médecin par l'admin → horaire du médecin →
orientation par l'assistant (et un cas d'urgence) → recherche → créneaux → réservation →
confirmation → email visible dans Mailpit → rejoindre la consultation → démarrer → terminer →
historique → statistiques admin. Chaque réponse validée contre son schéma. Sortie lisible, étape par étape.
Périmètre : dossier e2e/ et cible make e2e (accord d'Oumar dans le rapport).
Rends le rapport « Agent Dev ».
```
