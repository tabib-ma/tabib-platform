# Backlog

Toutes les tâches du développement. Chaque ligne devient une fiche (issue « Tâche ») au moment de
commencer, pas avant. Le niveau est fixé ici ; seul Oumar le change.

**Responsables :** O = Oumar (critique) · A = Aubed (souple).
**Statut :** à faire · en cours · fusionné (#PR). Oumar met à jour la colonne après chaque fusion.

Une tâche ne commence que si toutes ses dépendances sont fusionnées. Les contrats étant figés,
deux tâches sans dépendance entre elles avancent en parallèle.

## Socle — platform-starter (O)

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| ST-01 | Outbox : table, `OutboxEventPublisher`, `KafkaOutboxRelay`, `EventEnvelopeFactory` | N3 | — | events/envelope.schema.json | à faire |
| ST-02 | Consommateur idempotent : `IdempotentEventHandler`, événements traités, DLQ | N3 | ST-01 | events/envelope.schema.json, asyncapi | à faire |
| ST-03 | Erreurs et traçabilité : `GlobalExceptionHandler`, `CorrelationIdFilter` | N3 | — | http/problem-detail.schema.json, errors/common-errors.json | à faire |
| ST-04 | `IdempotencyFilter` (en-tête `Idempotency-Key`) | N3 | ST-03 | contracts/README.md (en-têtes), errors/common-errors.json | à faire |
| ST-05 | Outil de test partagé : valider un JSON contre un schéma de `contracts/` | N2 | — | tous les schémas | à faire |

ST-05 est prioritaire : tous les tests de conformité des autres tâches l'utilisent.

## Infrastructure (A, sauf mention)

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| IN-01 | discovery-server : démarrage, santé, enregistrement des services | N1 | — | — | à faire |
| IN-02 | config-server : lecture de `config-repo`, profils dev et prod | N2 | — | — | à faire |
| IN-03 | Secrets : OpenBao (AppRole), `.env.example`, `config-repo` (**O**) | N3 | IN-02 | — | à faire |
| IN-04 | docker-compose profil `core` : démarrage complet et contrôles de santé | N1 | IN-01, IN-02 | asyncapi (topics) | à faire |
| IN-05 | Profil `observability` : logs, métriques, traces | N1 | IN-04 | — | à faire |
| IN-06 | Données de démo et README de lancement | N1 | AP-05, FE-05 | — | à faire |

## api-gateway (O)

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| GW-01 | Routes, validation du JWT via JWKS, rôles par route | N3 | AU-02 | http/auth/jwt-claims.schema.json, jwks.schema.json, openapi/* | à faire |
| GW-02 | Filtres : corrélation, en-têtes de sécurité, en-têtes sensibles retirés, CORS | N3 | GW-01 | contracts/README.md (en-têtes) | à faire |
| GW-03 | Limitation de débit et `Retry-After`, erreurs de la passerelle | N3 | GW-01 | errors/common-errors.json | à faire |

## auth-service (O)

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| AU-01 | Inscription (`RegistrationService`, `PasswordPolicy`, Idempotency-Key), événement utilisateur | N3 | ST-01, ST-03, ST-04 | http/auth/register-request, user-profile, events/user-event | à faire |
| AU-02 | Clés et jetons : `SigningKeyService`, `JwtIssuer`, JWKS | N3 | ST-03 | http/auth/jwks, jwt-claims, token-response | à faire |
| AU-03 | Connexion et verrouillage (`LoginService`, `LoginAttemptService`) | N3 | AU-01, AU-02 | http/auth/login-request, login-response, errors/auth-errors.json | à faire |
| AU-04 | Rafraîchissement avec rotation (`RefreshTokenService`) | N3 | AU-03 | http/auth/token-response | à faire |
| AU-05 | MFA : activation, confirmation, vérification, codes de secours | N3 | AU-03 | http/auth/mfa-* | à faire |
| AU-06 | Administration des comptes (`AccountAdminService`, `AdminUserController`) | N3 | AU-03 | http/auth/user-page, user-status-request, events/user-event | à faire |

## doctor-service (A, sauf mention)

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| DO-01 | Spécialités : CRUD admin et liste publique | N1 | ST-03 | http/doctor/specialty*, errors/doctor-errors.json | à faire |
| DO-02 | Profil créé depuis l'événement utilisateur (`UserEventsListener`), mise à jour, `doctor-me` | N2 | ST-02, AU-01 | events/user-event, http/doctor/doctor-me, update-profile-request | à faire |
| DO-03 | Horaires et absences (`WeeklySchedule`) | N2 | DO-02 | http/doctor/schedule*, absence* | à faire |
| DO-04 | Recherche et fiche publique (`SearchDoctorsHandler`, `DoctorReadRepository`) | N2 | DO-02 | http/doctor/doctor-page, doctor-card, doctor-profile | à faire |
| DO-05 | Créneaux disponibles (`SlotCalculator`) | N2 | DO-03 | http/doctor/available-slots | à faire |
| DO-06 | Publication des horaires, ADR-28 (`ScheduleSnapshotPublisher`, `DoctorScheduleSnapshotBuilder`) — tests par **O** | N3 | ST-01, DO-03 | events/doctor-schedule-snapshot, events/doctor-event | à faire |
| DO-07 | Vérification d'un médecin par l'admin, événement médecin | N2 | DO-02, ST-01 | http/doctor/verification-request, events/doctor-event | à faire |

## appointment-service (O)

Le domaine (agrégat, statuts, créneau, événements, erreurs) est déjà fusionné.

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| AP-01 | Persistance : Flyway, `JpaAppointmentRepositoryAdapter`, `PersistenceMapper`, index `uq_doctor_slot_active` | N3 | — | — | à faire |
| AP-02 | Projection des horaires (`DoctorScheduleProjection`, `DoctorEventsListener`) | N3 | ST-02, DO-06 | events/doctor-schedule-snapshot, events/doctor-event | à faire |
| AP-03 | Réserver (`BookAppointmentHandler`, `BookingRuleChain`, outbox) | N3 | ST-01, ST-04, AP-01, AP-02 | http/appointment/book-appointment-request, appointment-detail, events/appointment-event | à faire |
| AP-04 | Confirmer, refuser, annuler | N3 | AP-03 | http/appointment/reject-*, cancel-*, events/appointment-event | à faire |
| AP-05 | Lectures : mes rendez-vous, détail, créneaux pris | N2 | AP-01 | http/appointment/appointment-page, appointment-view, appointment-detail, booked-slots | à faire |
| AP-06 | Téléconsultation : rejoindre, démarrer, terminer (adaptateur vidéo) | N3 | AP-04 | http/appointment/consultation-join, events/appointment-event | à faire |
| AP-07 | Planificateur : rappels et absences au rendez-vous | N2 | AP-04 | events/appointment-event | à faire |
| AP-08 | Statistiques (`AppointmentStatsProjection`) | N2 | AP-04 | http/appointment/appointment-stats | à faire |

## notification-service (A)

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| NO-01 | Destinataires depuis les événements utilisateur (`RecipientProjectionHandler`) | N2 | ST-02, AU-01 | events/user-event | à faire |
| NO-02 | Écouter les rendez-vous et notifier (`AppointmentEventsListener`, `NotifyParticipantsHandler`) | N2 | NO-01, AP-03 | events/appointment-event, notification/event-mapping.json | à faire |
| NO-03 | Gabarits et envoi (`TemplateFactory`, `SmtpNotificationSender`) | N2 | NO-02 | notification/email-context.schema.json | à faire |

## assistant-service (O)

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| AS-01 | Politique de sécurité médicale : urgence détectée avant toute IA (`MedicalSafetyPolicy`) | N3 | ST-03 | http/assistant/orientation-*, errors/assistant-errors.json | à faire |
| AS-02 | Orientation par l'IA : chaîne de décorateurs, anonymisation (`SpringAiAssistantAdapter`) | N3 | AS-01 | http/assistant/orientation-response | à faire |
| AS-03 | Suggestion de médecins (`DoctorSearchTool`, `HttpDoctorSearchAdapter`) | N2 | AS-02, DO-04 | http/doctor/doctor-card | à faire |

## frontend (A, sauf mention)

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| FE-01 | Socle : types orval, `apiFetch`, `AuthProvider`, `tokenStore`, gardes de rôle — relu par **O** | N2 | — | openapi/*, http/problem-detail | à faire |
| FE-02 | Données simulées (MSW) générées depuis l'OpenAPI | N1 | FE-01 | openapi/*, examples/valid | à faire |
| FE-03 | Écrans d'inscription, de connexion et de MFA | N2 | FE-02 | openapi/auth-service.yaml | à faire |
| FE-04 | Patient : recherche, fiche médecin, créneaux, réservation | N1 | FE-02 | openapi/doctor-service.yaml, appointment-service.yaml | à faire |
| FE-05 | Patient : historique, annulation, rejoindre la consultation | N1 | FE-04 | openapi/appointment-service.yaml | à faire |
| FE-06 | Espace médecin : profil, horaires, absences, demandes, démarrer | N1 | FE-02 | openapi/doctor-service.yaml, appointment-service.yaml | à faire |
| FE-07 | Espace admin : comptes, vérification, spécialités, indicateurs | N1 | FE-02 | openapi/auth-service.yaml, doctor-service.yaml, appointment-stats | à faire |
| FE-08 | Assistant : saisie, orientation, affichage de l'urgence | N1 | FE-02 | openapi/assistant-service.yaml | à faire |
| FE-09 | Branchement sur la vraie API (MSW désactivé hors tests) | N2 | FE-03…FE-08, GW-02 | openapi/* | à faire |

## Bout en bout (O)

| ID | Tâche | Niv. | Dépend de | Contrats principaux | Statut |
| --- | --- | --- | --- | --- | --- |
| E2E-01 | Parcours inscription → réservation → confirmation → consultation, sur la plateforme démarrée | N3 | AP-06, NO-03, FE-09 | tous | à faire |
| E2E-02 | Répétition de la démo, corrections | N2 | E2E-01, IN-06 | — | à faire |

## Calendrier indicatif

| Semaine | Oumar | Aubed |
| --- | --- | --- |
| 1 | ST-05, ST-01, ST-03, ST-02, ST-04 | IN-01, IN-02, DO-01, FE-01, FE-02 |
| 2 | AU-01 à AU-04, AP-01 | DO-02, DO-03, DO-04, FE-03, IN-04 |
| 3 | AU-05, AU-06, GW-01 à GW-03, IN-03, AP-02 | DO-05, DO-06, DO-07, NO-01, FE-04 |
| 4 | AP-03 à AP-06, AS-01 | NO-02, NO-03, FE-05 à FE-08, IN-05 |
| 5 | AP-07, AP-08, AS-02, AS-03, E2E-01, E2E-02 | FE-09, IN-06, corrections |
