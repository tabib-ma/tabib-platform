# Prompts d'Aubed, dans l'ordre

Lire d'abord [README.md](README.md). Chaque prompt se colle **en entier** dans une session neuve,
ouverte dans le dossier de travail de la tâche. Les PR visent `dev`.

**Ordre et parallélisme :** les tâches d'une même ligne peuvent tourner en même temps (une session
et un dossier chacune). On ne passe à la ligne suivante que lorsque les dépendances sont fusionnées.

| Jour | Tâches (en parallèle sur une ligne) |
| --- | --- |
| Mardi | 1. IN-R · DO-01 · FE-01 → 2. DO-02 · DO-03 · FE-03 |
| Mercredi | 3. DO-04 · DO-05 → 4. DO-06 (N3) · FE-04 · FE-08 |
| Jeudi (avant 18 h) | 5. NO-R1 · FE-05 · FE-06 → 6. NO-R2 · FE-07 |
| Jeudi (après le gel de 18 h) | 7. IN-06 |

---

## 1. IN-R — Faire démarrer discovery, config et le compose `core` (N1)

Branche : `feat/infra-inr-demarrage`

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche IN-R — Faire démarrer discovery-server, config-server et le profil docker-compose core.

Lis d'abord : AGENTS.md, CONTRIBUTING.md, docs/design/infrastructure.md, docker-compose.yml,
infrastructure/, config-repo/ (lecture seule), contracts/asyncapi/tabib-events.yaml, Makefile.

Critères :
1. make up démarre Postgres, Kafka, Valkey, Mailpit, discovery-server et config-server ; tous sont
   « healthy » (make ps).
2. discovery-server répond sur /actuator/health et affiche le tableau Eureka.
3. config-server sert la configuration de chaque service depuis config-repo/ (profil dev) ;
   un test d'intégration le vérifie pour au moins un service.
4. Un service métier démarré s'enregistre dans Eureka et lit sa configuration.
5. Les topics créés par infrastructure/kafka/create-topics.sh sont exactement ceux de l'AsyncAPI
   (user-events, doctor-events, doctor-schedules, appointment-events, plus leurs DLQ si prévues).

Périmètre : discovery-server/, config-server/, docker-compose.yml, infrastructure/.
Hors périmètre : config-repo/ (si un changement y est nécessaire, arrête-toi et décris-le),
OpenBao (on utilise .env pour le rendu), observabilité.
Secrets : uniquement dans .env (jamais commité) ; tu peux compléter .env.example avec des valeurs factices.
Rends le rapport « Agent Dev ».
```

## 2. DO-01 — Gérer les spécialités (N1)

Branche : `feat/doctor-do01-specialites` · Dépend de : rien (le starter arrive en parallèle ; utilise ce qui existe).

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche DO-01 — Gérer les spécialités médicales.

Lis d'abord : AGENTS.md, CONTRIBUTING.md §4, docs/design/README.md, docs/design/doctor-service.md
(package specialty/), contracts/openapi/doctor-service.yaml (chemins /api/specialties et
/api/admin/specialties…), contracts/http/doctor/specialty.schema.json, specialty-request.schema.json,
contracts/errors/doctor-errors.json, contracts/errors/common-errors.json.

Critères :
1. GET /api/specialties (public) rend les spécialités actives ; chaque élément valide specialty.schema.json.
2. POST /api/admin/specialties (ADMIN) crée une spécialité ; code déjà pris → 409 DOC_SPECIALTY_TAKEN.
3. PUT /api/admin/specialties/{code} (ADMIN) modifie le nom ; code inconnu → 404 DOC_SPECIALTY_UNKNOWN.
4. DELETE /api/admin/specialties/{code} (ADMIN) supprime si inutilisée, sinon 409 DOC_SPECIALTY_IN_USE.
5. Un rôle autre qu'ADMIN sur /api/admin/** → 403 COMMON_FORBIDDEN.
6. Migration Flyway de la table des spécialités, avec quelques spécialités de départ
   (GENERAL_MEDICINE, CARDIOLOGY, DERMATOLOGY, PEDIATRICS, PSYCHIATRY…).
7. Tests de conformité : réponses et erreurs validées contre leurs schémas.

Classes : SpecialtyController, SpecialtyAdminController, Specialty, SpecialtyRequest, SpecialtyService,
SpecialtyRepository, SpecialtyEntity, DoctorErrorCode, DoctorException.
Périmètre : doctor-service/.
Hors périmètre : profils, horaires, recherche.
Rends le rapport « Agent Dev ».
```

## 3. FE-01 — Poser le socle du front (N1, relu par Oumar)

Branche : `feat/frontend-fe01-socle`

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests (Vitest), avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche FE-01 — Socle du front : client API généré, authentification, routes par rôle.

Lis d'abord : AGENTS.md, docs/design/frontend.md, frontend/ (structure existante),
contracts/openapi/*.yaml, contracts/http/problem-detail.schema.json, contracts/http/auth/token-response.schema.json,
contracts/http/auth/jwt-claims.schema.json, contracts/errors/*.json.

Critères :
1. orval génère le client et les types depuis contracts/openapi/ (script npm, sortie dans shared/api/generated,
   non éditée à la main).
2. Tous les appels passent par apiFetch (shared/api/apiClient.ts) : ajoute le jeton, X-Correlation-Id,
   Idempotency-Key sur les POST qui l'exigent, et transforme les erreurs problem+json en ApiError (code, status).
3. AuthProvider et tokenStore gèrent seuls les jetons (en mémoire ; pas de localStorage pour le jeton d'accès).
4. ProtectedRoute redirige vers /login sans session et rend 403 si le rôle ne correspond pas
   (PATIENT, DOCTOR, ADMIN, lus dans les claims).
5. Layouts par rôle et routes vides pour chaque espace ; doctor-space et admin chargés à la demande.
6. Les messages d'erreur affichés viennent d'une table code → message (codes des contracts/errors).

Périmètre : frontend/.
Hors périmètre : écrans métier (ils viennent dans d'autres tâches), MFA, MSW.
Dépendance npm : orval (dev). Aucune autre sans accord.
Rends le rapport « Agent Dev ».
```

## 4. DO-02 — Créer et mettre à jour le profil médecin (N1)

Branche : `feat/doctor-do02-profil` · Dépend de : ST-R2 (consommateur idempotent) et AU-R (événement utilisateur), côté Oumar.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche DO-02 — Créer le profil médecin depuis l'événement utilisateur et le mettre à jour.

Lis d'abord : AGENTS.md, docs/design/doctor-service.md (packages profile/ et events/),
contracts/events/user-event.schema.json, contracts/events/envelope.schema.json,
contracts/openapi/doctor-service.yaml (/api/doctors/me), contracts/http/doctor/doctor-me.schema.json,
update-profile-request.schema.json, doctor-profile.schema.json, contracts/errors/doctor-errors.json,
platform-starter (IdempotentEventHandler).

Critères :
1. Un événement USER_REGISTERED avec le rôle DOCTOR crée un profil en statut PENDING ;
   le même événement rejoué ne crée pas de second profil (IdempotentEventHandler).
2. Un événement d'un autre rôle est ignoré.
3. GET /api/doctors/me (DOCTOR) rend doctor-me.schema.json ; profil absent → 404 DOC_PROFILE_NOT_FOUND.
4. PUT /api/doctors/me (DOCTOR) met à jour le profil (spécialités existantes seulement, sinon
   DOC_SPECIALTY_UNKNOWN) ; conflit de version → 409 DOC_VERSION_CONFLICT.
5. Migration Flyway du profil.
6. Tests : listener avec des événements de test conformes au schéma ; tests de conformité des réponses.

Classes : UserEventsListener, Doctor, VerificationStatus, DoctorRepository, MyProfileController,
UpdateProfileRequest, DoctorMe, UpdateProfileHandler.
Périmètre : doctor-service/.
Hors périmètre : vérification par l'admin (DO-07), recherche (DO-04).
Rends le rapport « Agent Dev ».
```

## 5. DO-03 — Saisir l'horaire hebdomadaire et les absences (N1)

Branche : `feat/doctor-do03-horaires` · Dépend de : DO-02.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche DO-03 — Horaire hebdomadaire et absences du médecin.

Lis d'abord : AGENTS.md, docs/design/doctor-service.md (package schedule/),
contracts/openapi/doctor-service.yaml (/api/doctors/me/schedule, /api/doctors/me/absences,
/api/doctors/{id}/schedule), contracts/http/doctor/schedule.schema.json, schedule-request.schema.json,
absence.schema.json, absence-request.schema.json, contracts/errors/doctor-errors.json.

Critères :
1. PUT /api/doctors/me/schedule remplace l'horaire hebdomadaire ; GET le rend conforme au schéma.
2. Plages qui se chevauchent → 409 DOC_SCHEDULE_OVERLAP ; plage invalide (fin avant début, durée
   de créneau incohérente) → 400 DOC_SCHEDULE_INVALID.
3. POST et DELETE d'absences ; absence invalide → 400 DOC_ABSENCE_INVALID.
4. GET /api/doctors/{id}/schedule (public) rend l'horaire d'un médecin.
5. WeeklySchedule porte les règles (test unitaire sans Spring) ; migration Flyway.
6. Tests de bornes : minuit, plage d'une seule durée de créneau, absences qui chevauchent l'horaire.

Classes : ScheduleController, ScheduleRequest, Schedule, AbsenceRequest, Absence, ScheduleService,
WeeklySchedule, WeeklySlot, AbsenceEntity, WeeklySlotRepository, AbsenceRepository.
Périmètre : doctor-service/.
Hors périmètre : calcul des créneaux (DO-05), publication (DO-06).
Rends le rapport « Agent Dev ».
```

## 6. FE-03 — Écrans d'inscription et de connexion (N1)

Branche : `feat/frontend-fe03-connexion` · Dépend de : FE-01.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests (Vitest), avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche FE-03 — Inscription et connexion.

Lis d'abord : AGENTS.md, docs/design/frontend.md (features/auth), contracts/openapi/auth-service.yaml
(/api/auth/register, /api/auth/login, /api/auth/me), contracts/http/auth/register-request.schema.json,
login-request.schema.json, login-response.schema.json, contracts/errors/auth-errors.json.

Critères :
1. Formulaire d'inscription (patient ou médecin) validé côté client selon register-request ;
   erreurs serveur affichées par code (AUTH_EMAIL_TAKEN, AUTH_WEAK_PASSWORD, COMMON_VALIDATION_FAILED).
2. Connexion : jetons remis à AuthProvider, redirection vers l'espace du rôle.
3. AUTH_INVALID_CREDENTIALS et AUTH_ACCOUNT_LOCKED affichés clairement, sans dire si l'email existe.
4. Déconnexion. Si login-response rend la variante MFA, afficher « non disponible dans cette version ».
5. Libellés, navigation au clavier, messages d'erreur liés aux champs.

Périmètre : frontend/src/features/auth/, frontend/src/app/ (routes).
Hors périmètre : écrans MFA.
Rends le rapport « Agent Dev ».
```

## 7. DO-04 — Rechercher les médecins et afficher la fiche publique (N1)

Branche : `feat/doctor-do04-recherche` · Dépend de : DO-02.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche DO-04 — Recherche de médecins et fiche publique.

Lis d'abord : AGENTS.md, docs/design/doctor-service.md (profile/query/),
contracts/openapi/doctor-service.yaml (GET /api/doctors, GET /api/doctors/{id}),
contracts/http/doctor/doctor-page.schema.json, doctor-card.schema.json, doctor-profile.schema.json,
contracts/errors/doctor-errors.json.

Critères :
1. GET /api/doctors?specialty=&page=&size= rend uniquement les médecins VERIFIED, paginés,
   conformes à doctor-page.schema.json ; size > 100 refusé.
2. Filtre par code de spécialité ; code inconnu → liste vide (pas d'erreur), sauf si le contrat dit autrement.
3. GET /api/doctors/{id} rend doctor-profile.schema.json ; médecin inconnu ou non vérifié → 404 DOC_NOT_FOUND.
4. Lecture via DoctorReadRepository (projection), sans charger les entités complètes.
5. Tests d'intégration avec Postgres (Testcontainers) pour la requête de recherche.

Classes : DoctorController, SearchDoctorsHandler, DoctorReadRepository, DoctorCard, DoctorProfile, DoctorPage.
Périmètre : doctor-service/.
Rends le rapport « Agent Dev ».
```

## 8. DO-05 — Calculer les créneaux disponibles (N1)

Branche : `feat/doctor-do05-creneaux` · Dépend de : DO-03.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche DO-05 — Créneaux disponibles d'un médecin.

Lis d'abord : AGENTS.md, docs/design/doctor-service.md (SlotCalculator, Slot),
contracts/openapi/doctor-service.yaml (GET /api/doctors/{id}/slots?from=&to=),
contracts/http/doctor/available-slots.schema.json, contracts/errors/doctor-errors.json.

Critères :
1. Les créneaux = horaire hebdomadaire découpé par durée de créneau, moins les absences, entre from et to.
2. Plage from–to trop longue (au-delà de la limite du contrat) → 400 DOC_SLOTS_RANGE_TOO_LONG.
3. Les créneaux passés ne sont pas proposés (horloge injectée, jamais Instant.now() en dur).
4. Fuseau horaire : Africa/Casablanca pour l'horaire, instants UTC dans la réponse.
5. SlotCalculator est testé sans Spring : bornes de journée, absence sur une partie de plage,
   absence sur toute la journée, durée qui ne divise pas la plage.
6. Réponse conforme à available-slots.schema.json.

Note : les créneaux déjà réservés sont connus d'appointment-service (GET /api/doctors/{id}/booked-slots) ;
le front croise les deux. Tu n'appelles pas appointment-service.
Périmètre : doctor-service/.
Rends le rapport « Agent Dev ».
```

## 9. DO-06 — Publier les horaires vers appointment (N3, ADR-28)

Branche : `feat/doctor-do06-publication-horaires` · Dépend de : DO-03 et ST-R2.
**Trois sessions.** Oumar relit et verrouille les tests avant la session Dev.

### 9a. Agent Tests

```text
Rôle : Agent Tests. Applique AGENTS.md. Tu écris UNIQUEMENT des tests. Niveau N3.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche DO-06 — Publier l'instantané d'horaire d'un médecin sur le topic compacté doctor-schedules (ADR-28).

Lis d'abord : AGENTS.md, docs/design/doctor-service.md (ScheduleSnapshotPublisher,
DoctorScheduleSnapshotBuilder), contracts/events/doctor-schedule-snapshot.schema.json,
contracts/events/envelope.schema.json, contracts/asyncapi/tabib-events.yaml (canal doctor-schedules),
contracts/examples/valid/ et invalid/ pour doctor-schedule-snapshot, platform-starter (outbox).

Extrait ADR-28 : appointment-service garde une projection locale des horaires de chaque médecin,
alimentée par un topic compacté (clé = identifiant du médecin, dernière valeur = horaire complet).
appointment ne fait plus d'appel REST à doctor pour réserver.

Écris des tests pour :
1. Toute modification de l'horaire ou des absences d'un médecin VERIFIED écrit un instantané complet
   dans l'outbox, dans la même transaction (échec de la transaction → rien dans l'outbox).
2. L'instantané valide doctor-schedule-snapshot.schema.json et l'enveloppe valide envelope.schema.json ;
   la clé Kafka est l'identifiant du médecin.
3. La vérification d'un médecin (passage à VERIFIED) publie son instantané ; un médecin non vérifié
   ne publie rien.
4. Deux modifications successives publient deux instantanés, le second complet (pas un delta).
5. Aucune donnée personnelle hors de ce que prévoit le schéma.
6. Un test d'intégration (Testcontainers Kafka) lit le message sur doctor-schedules.
Noms de classes : ceux de docs/design/doctor-service.md. Rends le rapport « Agent Tests ».
```

### 9b. Agent Dev (après le verrou)

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N3. Verrou : <sha>.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche DO-06 — Publication des horaires (ADR-28). Tests verrouillés : <chemins>.
Lis les mêmes fichiers que l'Agent Tests, plus les tests verrouillés.
Objectif : faire passer les tests verrouillés sans les modifier.
Classes : ScheduleSnapshotPublisher, DoctorScheduleSnapshotBuilder (Builder), mapper d'événement pour l'outbox.
Périmètre : doctor-service/. Taille max : 300 lignes.
Avant de rendre : make qa-fast, make locked-tests LOCK=<sha>, make it (doctor-service).
Rends le rapport « Agent Dev ».
```

### 9c. Agent Revue

```text
Rôle : Agent Revue. Applique AGENTS.md. Tu ne modifies AUCUN fichier. Niveau N3.
Tâche DO-06. Lis : docs/workflow/revue.md, docs/design/doctor-service.md,
contracts/events/doctor-schedule-snapshot.schema.json, contracts/events/envelope.schema.json, l'issue.
Diff : git diff origin/dev...HEAD. Applique toute la grille, sections 4 (outbox, transaction) et 5 comprises.
Rends le rapport « Agent Revue ».
```

## 10. FE-04 — Patient : rechercher, voir un médecin, réserver (N1)

Branche : `feat/frontend-fe04-reservation` · Dépend de : FE-01 (les API peuvent arriver en parallèle).

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests (Vitest), avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche FE-04 — Parcours patient : recherche, fiche médecin, créneaux, réservation.

Lis d'abord : AGENTS.md, docs/design/frontend.md (features/doctors, features/appointments),
contracts/openapi/doctor-service.yaml (GET /api/specialties, /api/doctors, /api/doctors/{id},
/api/doctors/{id}/slots), contracts/openapi/appointment-service.yaml (POST /api/appointments,
GET /api/doctors/{doctorId}/booked-slots), contracts/errors/appointment-errors.json.

Critères :
1. Recherche par spécialité, liste paginée de cartes médecin.
2. Fiche médecin et créneaux de la semaine : créneaux disponibles moins créneaux déjà pris.
3. Réservation d'un créneau avec un motif ; Idempotency-Key générée une fois par tentative ;
   201 → écran de confirmation « en attente de validation du médecin ».
4. APPT_SLOT_TAKEN → message clair et rafraîchissement des créneaux ; autres codes affichés via la table.
5. Le motif n'est jamais écrit dans la console, l'URL ni le stockage du navigateur.

Périmètre : frontend/src/features/doctors/, frontend/src/features/appointments/, routes patient.
Rends le rapport « Agent Dev ».
```

## 11. NO-R1 — Notifier les participants (N1)

Branche : `feat/notification-nor1-ecoute` · Dépend de : ST-R2, AU-R, AP-03 (côté Oumar).

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche NO-R1 — Connaître les destinataires et créer les notifications à partir des événements.

Lis d'abord : AGENTS.md, docs/design/notification-service.md, contracts/events/user-event.schema.json,
contracts/events/appointment-event.schema.json, contracts/events/envelope.schema.json,
contracts/notification/event-mapping.json, contracts/notification/email-context.schema.json,
platform-starter (IdempotentEventHandler).

Critères :
1. UserEventsListener tient l'annuaire des destinataires (identifiant → email, nom affiché).
2. AppointmentEventsListener applique event-mapping.json : une notification par (eventId, destinataire),
   avec le modèle indiqué.
3. Un événement rejoué ne crée aucune notification de plus.
4. Aucune donnée de santé (motif) dans la notification ni dans les logs.
5. APPOINTMENT_REMINDER_DUE peut être ignoré pour le rendu (aucun producteur), mais pas faire échouer.
6. Migration Flyway ; tests avec des événements conformes aux schémas.

Classes : UserEventsListener, AppointmentEventsListener, RecipientProjectionHandler,
NotifyParticipantsHandler, Notification, NotificationStatus, Recipient, RecipientDirectory,
NotificationRepository, JpaNotificationAdapter, JpaRecipientDirectory.
Périmètre : notification-service/. Hors périmètre : envoi réel (NO-R2).
Rends le rapport « Agent Dev ».
```

## 12. FE-05 — Patient : historique, annulation, téléconsultation (N1)

Branche : `feat/frontend-fe05-historique` · Dépend de : FE-04.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests (Vitest), avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche FE-05 — Mes rendez-vous, annulation, rejoindre la consultation.

Lis d'abord : AGENTS.md, docs/design/frontend.md (features/appointments),
contracts/openapi/appointment-service.yaml (/api/appointments/me, /api/appointments/{id},
/cancel, /consultation/join), contracts/http/appointment/*.schema.json concernés,
contracts/errors/appointment-errors.json.

Critères :
1. Liste paginée de mes rendez-vous avec leur statut ; détail d'un rendez-vous.
2. Annulation avec confirmation ; erreurs du contrat affichées (délai dépassé, statut incompatible).
3. Bouton « Rejoindre » actif seulement dans la fenêtre de consultation ; ouvre la salle Jitsi
   renvoyée par /consultation/join (nouvel onglet ou iframe).
4. Statuts affichés en français, couleur et texte (pas seulement la couleur).

Périmètre : frontend/src/features/appointments/.
Rends le rapport « Agent Dev ».
```

## 13. FE-08 — Assistant d'orientation (N1)

Branche : `feat/frontend-fe08-assistant` · Dépend de : FE-01.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests (Vitest), avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche FE-08 — Écran de l'assistant d'orientation.

Lis d'abord : AGENTS.md, docs/design/frontend.md (features/assistant),
contracts/openapi/assistant-service.yaml, contracts/http/assistant/orientation-request.schema.json,
orientation-response.schema.json, contracts/errors/assistant-errors.json.

Critères :
1. Saisie de la question (limites du schéma), envoi, état de chargement (l'appel peut durer).
2. Réponse « urgence » (emergency=true) : bandeau rouge en tête, numéro 141 cliquable, message ;
   rien d'autre ne s'affiche avant.
3. Réponse « suggestion » : spécialité, niveau de confiance en mots, explication, cartes des médecins
   (lien vers leur fiche et la réservation).
4. Le disclaimer est toujours visible.
5. ASSIST_UNAVAILABLE (503) → message et lien vers la recherche par spécialité.
6. La question n'est jamais stockée (ni état persistant, ni URL, ni console).

Périmètre : frontend/src/features/assistant/.
Rends le rapport « Agent Dev ».
```

## 14. NO-R2 — Envoyer les emails (N1)

Branche : `feat/notification-nor2-emails` · Dépend de : NO-R1.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests, avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche NO-R2 — Gabarits et envoi des emails.

Lis d'abord : AGENTS.md, docs/design/notification-service.md, contracts/notification/email-context.schema.json,
contracts/notification/event-mapping.json.

Critères :
1. TemplateFactory choisit le gabarit par nom (welcome, appointment-requested, appointment-confirmed,
   appointment-rejected, appointment-cancelled) ; un gabarit Thymeleaf par nom, en français.
2. Le contexte de rendu valide email-context.schema.json ; aucun motif ni donnée de santé.
3. SmtpNotificationSender envoie via SMTP (Mailpit en local) ; statut de la notification mis à jour
   (SENT ou FAILED) ; échec temporaire réessayé, échec définitif journalisé sans contenu.
4. Test d'intégration avec un serveur SMTP de test (GreenMail ou Mailpit en conteneur).

Classes : TemplateFactory, TemplateRenderer, ThymeleafTemplateRenderer, NotificationSender,
SmtpNotificationSender, EmailContext, TemplateName.
Périmètre : notification-service/. Dépendance autorisée : spring-boot-starter-mail, spring-boot-starter-thymeleaf.
Rends le rapport « Agent Dev ».
```

## 15. FE-06 — Espace médecin (N1)

Branche : `feat/frontend-fe06-espace-medecin` · Dépend de : FE-01.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests (Vitest), avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche FE-06 — Espace médecin.

Lis d'abord : AGENTS.md, docs/design/frontend.md (features/doctor-space),
contracts/openapi/doctor-service.yaml (/api/doctors/me, /me/schedule, /me/absences, /api/specialties),
contracts/openapi/appointment-service.yaml (/api/appointments/me, /confirm, /reject,
/consultation/start, /consultation/end), contracts/errors/doctor-errors.json, appointment-errors.json.

Critères :
1. Profil : lecture et modification, choix des spécialités ; statut de vérification affiché.
2. Horaire hebdomadaire (éditeur simple par jour) et absences ; erreurs du contrat affichées.
3. Demandes en attente : confirmer, refuser avec un motif.
4. Rendez-vous du jour : démarrer et terminer la consultation, ouvrir la salle Jitsi.
5. Code chargé à la demande (route paresseuse), accessible au rôle DOCTOR seulement.

Périmètre : frontend/src/features/doctor-space/.
Rends le rapport « Agent Dev ».
```

## 16. FE-07 — Espace administrateur (N1)

Branche : `feat/frontend-fe07-espace-admin` · Dépend de : FE-01.

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1 : tu écris aussi les tests (Vitest), avant le code.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche FE-07 — Espace administrateur.

Lis d'abord : AGENTS.md, docs/design/frontend.md (features/admin),
contracts/openapi/auth-service.yaml (/api/admin/users, /api/admin/users/{id}/status),
contracts/openapi/doctor-service.yaml (/api/admin/specialties…, /api/admin/doctors/{id}/verification),
contracts/openapi/appointment-service.yaml (/api/admin/appointments/stats).

Critères :
1. Comptes : liste paginée, activer ou désactiver (AUTH_CANNOT_DISABLE_SELF affiché).
2. Médecins à vérifier : valider ou refuser.
3. Spécialités : créer, renommer, supprimer (DOC_SPECIALTY_IN_USE affiché).
4. Indicateurs : chiffres de appointment-stats en cartes et un graphique simple.
5. Code chargé à la demande, rôle ADMIN seulement.

Périmètre : frontend/src/features/admin/.
Rends le rapport « Agent Dev ».
```

## 17. IN-06 — Données de démo et README de lancement (N1, jeudi après le gel)

Branche : `docs/infra-in06-demo`

```text
Rôle : Agent Dev. Applique AGENTS.md. Niveau N1.
Commits : garde l'identité Git déjà configurée sur ce poste (git config user.name et user.email) ;
ne la change pas, et n'ajoute aucune ligne « Co-authored-by » ni « Generated with ».
Tâche IN-06 — Données de démo et README de lancement.

Lis d'abord : AGENTS.md, README.md, Makefile, docker-compose.yml, contracts/openapi/*.yaml.

Critères :
1. Un script (make demo-data) crée par les API publiques : 1 admin, 4 médecins vérifiés de spécialités
   différentes avec horaires, 2 patients, quelques rendez-vous dans des statuts variés.
   Données fictives et neutres ; mots de passe de démo seulement dans .env.example.
2. README : prérequis, make up, make demo-data, URL du front, comptes de démo, parcours de démo
   pas à pas, Mailpit pour voir les emails.
3. Le script est rejouable (il ne casse pas si les données existent).

Périmètre : scripts de démo (dossier infrastructure/demo/), README.md, Makefile (cible demo-data
uniquement — demande l'accord d'Oumar dans le rapport).
Rends le rapport « Agent Dev ».
```
