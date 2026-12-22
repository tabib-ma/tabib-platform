# Plan de rendu en 4 jours

Ce plan **remplace le calendrier de `backlog.md`** jusqu'au rendu au professeur, **vendredi 25 décembre à 9 h 30**. Les
identifiants de tâche restent ceux du backlog. Le cadre (`cycle-de-dev.md`) s'applique, avec les
allègements de la section 3.

## 1. Ce qu'on livre

> Un patient s'inscrit et se connecte. Il décrit son besoin à l'assistant IA, qui lui propose une
> spécialité et des médecins vérifiés (ou le numéro d'urgence). Il réserve un créneau. Le médecin
> confirme. Les deux reçoivent un email. Ils rejoignent la téléconsultation. L'admin vérifie les
> médecins, gère les comptes et les spécialités, et voit les chiffres.

## 2. Ce qu'on coupe

Les tâches coupées sont présentées dans le rapport comme « perspectives ». Leur conception et leurs
contrats existent déjà ; c'est un argument.

| Coupé | Remplacé par |
| --- | --- |
| AU-04 rotation des jetons, AU-05 MFA | Connexion simple : `login-response` rend toujours la variante « jetons » |
| GW-03 limitation de débit, IN-05 observabilité | — |
| IN-03 OpenBao | Variables dans `.env` (non commité), lues par la configuration |
| AP-07 rappels et absences au rendez-vous | — |
| AP-08 projection des statistiques | Requêtes de comptage directes |
| FE-02 données simulées (MSW) | Front branché directement sur l'API |
| Assistant : cache, métriques, tool calling, journal | Voir AS-R ci-dessous : garde-fou, anonymisation, LLM, recherche HTTP |
| Visio intégrée | Lien Jitsi Meet construit à partir de l'identifiant du rendez-vous |

## 3. Le processus allégé

| Règle | Pendant les 4 jours |
| --- | --- |
| Contrats, CI, ArchUnit, conformité aux contrats | **Inchangés.** Aucune exception. |
| N3 (tests écrits d'abord, verrou, relecture ligne à ligne par Oumar) | Seulement : AU-R (auth), AP-03 (réservation), AS-R1 (urgence) |
| Tout le reste | N1 : l'Agent Dev écrit tests et code ; le pilote relit le diff |
| Agent Revue | Obligatoire pour les trois tâches N3 ; facultatif ailleurs |
| Taille des PR | 400 lignes ; une PR peut regrouper deux tâches liées d'un même service |
| Agents en parallèle | 2 à 3 par personne, un dossier par tâche : `git worktree add ../tabib-<id> -b <branche>` |
| Fusions | 3 fenêtres par jour : **12 h, 17 h, 22 h**. Après chaque fenêtre, chacun fait `git merge origin/dev`. Le soir, si le parcours du jour marche : livraison `dev → main` et tag `v0.<jour>` |
| Fin de journée | Le parcours du jour marche sur `make up`, sinon le lendemain matin sert à finir |
| Gel du code | **Jeudi 18 h** : plus de fonctionnalité, seulement des corrections dans `dev` ; livraison dans `main` et tag `v1.0` jeudi à 22 h au plus tard |

## 4. Les tâches regroupées pour le rendu

| ID | Contenu | Niv. | Qui |
| --- | --- | --- | --- |
| ST-R1 | ST-05 outil de conformité + ST-03 erreurs et corrélation | N1 | O |
| ST-R2 | ST-01 outbox et relais + ST-02 consommateur idempotent | N1 (tests d'intégration obligatoires) | O |
| ST-R3 | Sécurité commune (JWT, `CurrentUser`) et exigence MFA réglable (`tabib.security.mfa-required`, `false` en dev) | N1 (tests de sécurité obligatoires) | O |
| AU-R | AU-01 inscription + AU-02 clés, JWT, JWKS + AU-03 connexion (sans MFA) | N3 | O |
| GW-R | GW-01 routes, JWT, rôles + GW-02 corrélation et CORS | N1 | O |
| AU-06 | Administration des comptes | N1 | O |
| DO-07 | Vérification d'un médecin (dans doctor-service, en accord avec Aubed) | N1 | O |
| AP-R1 | AP-01 persistance + AP-02 projection des horaires | N1 | O |
| AP-03 | Réserver | N3 | O |
| AP-R2 | AP-04 confirmer, refuser, annuler + AP-05 lectures | N1 | O |
| AP-06 | Téléconsultation (lien Jitsi), démarrer, terminer | N1 | O |
| AS-R1 | Garde-fou d'urgence `MedicalSafetyPolicy` | N3 | O |
| AS-R2 | Orientation par le LLM, anonymisation, contrôle des codes, recherche de médecins | N1 | O |
| IN-R | IN-01 discovery + IN-02 config-server + IN-04 compose `core` | N1 | A |
| DO-01 … DO-06 | Comme le backlog ; DO-06 reste N3 (tests relus par O) | N1, DO-06 N3 | A |
| NO-R | NO-01 + NO-02 + NO-03 en deux PR | N1 | A |
| FE-01, FE-03 … FE-09 | Comme le backlog, sans MSW ; FE-01 relu par O | N1 | A |
| IN-06 | Données de démo, README | N1 | A |
| E2E-01 | Parcours complet | N1 | O |

## 5. Jour par jour (3 jours : rendu vendredi 9 h 30)

### Mardi 22 — le socle

| Oumar | Aubed |
| --- | --- |
| ST-R1, ST-R2 et ST-R3 en parallèle | IN-R, DO-01 et FE-01 en parallèle |
| AU-R (N3) | DO-02 profil, DO-03 horaires et absences |
| GW-R | FE-03 écrans de connexion |

**Critère du soir :** inscription et connexion depuis le front, à travers la gateway ; un médecin
saisit ses horaires. Livraison `v0.1`.

### Mercredi 23 — la réservation

| Oumar | Aubed |
| --- | --- |
| AP-R1, puis AP-03 (N3) | DO-04 recherche, DO-05 créneaux |
| AP-R2 | DO-06 publication des horaires (N3, tests relus par Oumar **avant midi**) |
| DO-07 vérification d'un médecin (la recherche n'affiche que les médecins vérifiés) | FE-04 patient : recherche, fiche, créneaux, réservation ; FE-08 assistant (sur le contrat) |

**Critère du soir :** un médecin vérifié apparaît dans la recherche ; un patient réserve, le médecin
confirme ; deux réservations simultanées du même créneau donnent un seul rendez-vous. Livraison `v0.2`.

### Jeudi 24 — l'assistant, le reste du parcours, puis gel

| Heure | Oumar | Aubed |
| --- | --- | --- |
| 8 h – 18 h | AS-R1 (N3), puis AS-R2 ; AP-06 téléconsultation ; AU-06 seulement s'il reste du temps | NO-R1 puis NO-R2 (emails) ; FE-05 historique et rejoindre ; FE-06 espace médecin ; FE-07 espace admin |
| **18 h** | **Gel du code** : plus de fonctionnalité | |
| 18 h – 21 h | Parcours complet à la main sur `make up` (E2E-01 réduit à une liste d'étapes vérifiées), corrections bloquantes | IN-06 données de démo et README de lancement |
| 22 h | Livraison `dev → main`, tag `v1.0` | Captures d'écran pour le rapport |

### Vendredi 25 — rendu à 9 h 30

| Heure | Action |
| --- | --- |
| 7 h 30 | `git switch main && git pull`, `make up`, `make demo-data`, répétition complète de la démo |
| 9 h 30 | Rendu et démonstration, sur le tag `v1.0` |

Aucun commit le vendredi matin.

### Si on prend du retard : ce qu'on coupe, dans cet ordre

1. AU-06 administration des comptes (et la partie « comptes » de FE-07).
2. FE-07 réduit à la vérification des médecins et aux chiffres.
3. NO-R2 : les notifications restent enregistrées, sans envoi d'email.
4. AS-R2 : l'assistant garde la détection d'urgence et propose la recherche par spécialité.

On ne coupe jamais : inscription et connexion, réservation sans doublon, confirmation, téléconsultation.

## 6. L'assistant IA simplifié (AS-R1, AS-R2)

Le contrat ne change pas : `contracts/http/assistant/orientation-request.schema.json` →
`orientation-response.schema.json` (`oneOf` urgence / suggestion), erreurs `ASSIST_QUESTION_INVALID`
et `ASSIST_UNAVAILABLE`.

```
AssistantController → OrientPatientHandler
   1. MedicalSafetyPolicy.screen(question)        ── urgence ? → EmergencyAlert (141), sans LLM
   2. AnonymizingAiAssistant → SpringAiAssistantAdapter (ChatClient)
                                                  ── rend un code de spécialité + confiance + explication
   3. MedicalSafetyPolicy.sanitize(...)           ── code hors de la liste des spécialités actives → médecine générale, LOW
   4. DoctorSearchPort (HttpDoctorSearchAdapter)  ── GET /api/doctors?specialty=<code>&size=5
   → SpecialtySuggestion
```

| Gardé | Coupé pour le rendu |
| --- | --- |
| `MedicalSafetyPolicy` (mots-clés d'urgence, `screen` et `sanitize`) | `CachingAiAssistant`, `MeteredAiAssistant` |
| `AnonymizingAiAssistant` (retire noms, téléphones, emails, numéros avant l'appel) | `DoctorSearchTool` (tool calling) |
| `SpringAiAssistantAdapter` derrière `AiAssistantPort` | `JpaOrientationLog` |
| `HttpDoctorSearchAdapter` derrière `DoctorSearchPort` | Fournisseur Ollama (V2) |
| Délai de 30 s → `ASSIST_UNAVAILABLE` (503) ; le front propose alors la recherche par spécialité | |

**Décisions à prendre par Oumar avant AS-R2 :**
- le fournisseur du LLM (celui dont vous avez une clé), donc la dépendance
  `org.springframework.ai:spring-ai-starter-model-<fournisseur>` (version gérée par le BOM) ;
- la clé dans `.env` (`TABIB_AI_API_KEY`), jamais dans `config-repo/` ni dans le code.

**Règles qui ne bougent pas :** la question n'est jamais stockée ni journalisée ; le LLM ne voit
que le texte anonymisé ; aucune formule de diagnostic dans la réponse ; l'urgence passe avant tout.

**Tests d'AS-R1 (N3), écrits avant le code :** chaque mot-clé d'urgence déclenche l'alerte sans
appel au LLM (le port `AiAssistantPort` est un double qui échoue s'il est appelé) ; une question
banale passe ; la réponse d'urgence valide le schéma.

## 7. Les fiches du mardi

Les prompts complets, dans l'ordre, sont dans [prompts/](prompts/README.md).

Chaque fiche se colle dans une issue « Tâche » et se complète avec le modèle de `fiche-tache.md`.

### ST-R1 — Outil de conformité, erreurs et corrélation (O, N1)
- **Contrats :** `contracts/http/problem-detail.schema.json`, `contracts/errors/common-errors.json`.
- **Critères :** (1) un utilitaire de test valide un JSON contre n'importe quel schéma de
  `contracts/`, références `$ref` comprises, et rend des messages lisibles ; (2) toute exception
  `<Service>Exception` devient un `application/problem+json` valide avec `code`, `status`,
  `correlationId` ; (3) l'en-tête `X-Correlation-Id` est repris ou créé, renvoyé et présent dans les logs.
- **Périmètre :** `platform-starter/`.

### ST-R2 — Outbox et consommateur idempotent (O, N1, intégration obligatoire)
- **Contrats :** `contracts/events/envelope.schema.json`, `contracts/asyncapi/`.
- **Critères :** (1) un événement enregistré dans la transaction métier est publié sur Kafka, et
  rien n'est publié si la transaction échoue ; (2) l'enveloppe publiée valide le schéma ;
  (3) un événement reçu deux fois n'est traité qu'une fois ; (4) un échec définitif part en DLQ.
- **Périmètre :** `platform-starter/`.

### AU-R — Inscription, jetons et connexion (O, N3)
- **Contrats :** `contracts/openapi/auth-service.yaml` (`/api/auth/register`, `/api/auth/login`,
  `/api/auth/me`, `/.well-known/jwks.json`) ; `contracts/http/auth/register-request`, `user-profile`,
  `login-request`, `login-response`, `token-response`, `jwt-claims`, `jwks` ;
  `contracts/events/user-event.schema.json` ; `contracts/errors/auth-errors.json`.
- **Critères :** (1) inscription valide → 201, profil conforme, événement utilisateur dans l'outbox ;
  (2) email déjà pris → 409 `AUTH_EMAIL_TAKEN` ; mot de passe faible → 400 `AUTH_WEAK_PASSWORD` ;
  (3) connexion valide → jetons conformes, claims conformes à `jwt-claims` ; (4) mauvais mot de
  passe → 401 `AUTH_INVALID_CREDENTIALS` ; 5 échecs en 15 min → 429 `AUTH_ACCOUNT_LOCKED` pendant 15 min ; (5) JWKS publie la clé
  publique et un jeton émis se vérifie avec elle ; (6) aucun mot de passe ni jeton dans les logs.
- **Hors périmètre :** MFA, rotation du rafraîchissement, administration.
- **Périmètre :** `auth-service/`.

### GW-R — Gateway (O, N1)
- **Contrats :** les cinq OpenAPI (routes), `jwt-claims`, `jwks`, `contracts/errors/common-errors.json`.
- **Critères :** (1) chaque route publique passe sans jeton ; (2) une route protégée sans jeton →
  401 `COMMON_UNAUTHORIZED`, avec un mauvais rôle → 403 `COMMON_FORBIDDEN` ; (3) `X-Correlation-Id`
  propagé ; (4) CORS autorisé pour le front local seulement.
- **Périmètre :** `api-gateway/`.

### IN-R — discovery, config, compose (A, N1)
- **Critères :** (1) `make up` démarre l'infrastructure, discovery et config-server en état sain ;
  (2) chaque service démarré s'enregistre dans Eureka et lit sa configuration ; (3) les topics de
  `infrastructure/kafka/create-topics.sh` correspondent à l'AsyncAPI.
- **Périmètre :** `discovery-server/`, `config-server/`, `infrastructure/`. `config-repo/` : demander à Oumar.

### DO-01 — Spécialités (A, N1)
- **Contrats :** `contracts/openapi/doctor-service.yaml` (spécialités) ; `contracts/http/doctor/specialty`,
  `specialty-request` ; `DOC_SPECIALTY_TAKEN`, `DOC_SPECIALTY_IN_USE`, `DOC_SPECIALTY_UNKNOWN`.
- **Critères :** liste publique des spécialités actives ; création, modification, désactivation par
  ADMIN seulement ; codes d'erreur du contrat.

### DO-02 — Profil médecin (A, N1)
- **Contrats :** `contracts/events/user-event.schema.json` ; `contracts/http/doctor/doctor-me`,
  `update-profile-request`, `doctor-profile` ; `DOC_PROFILE_NOT_FOUND`.
- **Critères :** un utilisateur inscrit avec le rôle DOCTOR crée un profil `PENDING` (événement
  rejoué = un seul profil) ; le médecin lit et met à jour son profil via `/api/doctors/me`.
- **Dépend de :** ST-R2, AU-R. En attendant, l'agent code et teste avec des événements de test.

### DO-03 — Horaires et absences (A, N1)
- **Contrats :** `contracts/http/doctor/schedule`, `schedule-request`, `absence`, `absence-request` ;
  `DOC_SCHEDULE_OVERLAP`, `DOC_SCHEDULE_INVALID`, `DOC_ABSENCE_INVALID`.
- **Critères :** le médecin définit son horaire hebdomadaire et ses absences ; chevauchements et
  plages invalides refusés avec le bon code.

### FE-01 + FE-03 — Socle et connexion (A, N1, relu par O)
- **Contrats :** `contracts/openapi/*.yaml` (types orval), `contracts/http/problem-detail.schema.json`.
- **Critères :** (1) types générés par orval, tous les appels passent par `apiFetch` ; (2) jetons
  gérés par `AuthProvider` et `tokenStore` seulement ; (3) routes protégées par rôle ; (4) écrans
  d'inscription et de connexion, messages d'erreur tirés des codes du contrat.
