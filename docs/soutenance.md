# Soutenance Tabib

Document préparé à partir du code de `dev` au commit `4be39e9` (24 décembre 2026). Le code fait foi.
**« À vérifier »** signale ce qui n'est pas testé, ou pas encore fusionné dans `dev`.

## 1. Présentation

Tabib est une plateforme de téléconsultation. Un patient cherche un médecin vérifié, réserve un
créneau, puis rejoint une visioconférence. Le médecin gère ses horaires et ses demandes.
L'administrateur vérifie les médecins, gère les comptes et les spécialités, et lit les chiffres.

| Élément | Choix |
| --- | --- |
| Backend | Java 25, Spring Boot 4.2, Spring Cloud ; un module Maven par service |
| Front | React, Vite, TypeScript |
| Données | PostgreSQL, une base par service ; migrations Flyway |
| Messages | Kafka, enveloppe d'événement commune, outbox transactionnelle |
| Sécurité | JWT RS256, contrôlé par la passerelle et par chaque service |
| Qualité | Contrats JSON, ArchUnit, Testcontainers, couverture JaCoCo, Trivy, Semgrep, gitleaks |

État des services dans `dev` :

| Service | État |
| --- | --- |
| auth-service | Inscription, connexion, rotation des refresh tokens, administration des comptes. Pas de MFA. |
| doctor-service | Recherche, fiche, horaires, absences, créneaux, vérification, spécialités |
| appointment-service | Réservation, décision, annulation, téléconsultation, rappels, absences, statistiques |
| notification-service | Modèles d'email et envoi SMTP écrits ; **écoute de Kafka pas encore fusionnée** (PR 131) : à vérifier |
| assistant-service | **Squelette** ; l'orientation par LLM n'est pas fusionnée : à vérifier |

## 2. Schéma des services

Trait plein : présent dans `dev`. Pointillé : prévu ou pas encore fusionné.

```mermaid
flowchart LR
  U[Navigateur] --> F[frontend<br/>React servi par nginx]
  F -->|/api| G[api-gateway<br/>JWT, rôles, CORS]
  G --> A[auth-service]
  G --> D[doctor-service]
  G --> R[appointment-service]
  G -.-> S[assistant-service<br/>squelette]
  R -->|REST : créneaux, nom du médecin| D
  A -->|outbox : user-events| K[(Kafka)]
  R -->|outbox : appointment-events| K
  K -->|user-events| D
  K -.->|user-events, appointment-events| N[notification-service]
  N -.->|SMTP| M[Mailpit]
  U -->|visioconférence| J[Jitsi Meet]
  S -.-> L[LLM externe]
  A --- P[(PostgreSQL<br/>une base par service)]
  D --- P
  R --- P
  N --- P
  S --- P
```

Pour la lisibilité, deux composants ne sont pas dessinés : `config-server`, qui donne leur
configuration à la passerelle et aux services, et `discovery-server` (Eureka), où ils s'enregistrent.

## 3. Démo de 10 minutes

### Avant de commencer

1. `make up`, attendre l'état « healthy », puis `make demo-data`. Le [README](../README.md) donne les
   adresses, les comptes et les commandes sans `make`. L'état `unhealthy` d'assistant-service est connu.
2. Ouvrir trois profils de navigateur : `patient1`, `generaliste`, `admin`.
3. **Préparer la téléconsultation.** Elle ne démarre que de 10 minutes avant à 30 minutes après
   l'heure prévue. Réserver avec `patient1`, puis accepter avec `generaliste`, un créneau qui commence
   pendant le passage. Horaires de démo : 9 h – 12 h et 14 h – 17 h, du lundi au samedi, par 20 minutes.
   Hors de ces heures, le médecin modifie d'abord son horaire dans **Mon profil**.
4. Répéter tout le parcours. Ce scénario vient de la lecture du code : **à vérifier** sur la plateforme.

### Déroulé

| Temps | Compte | Action | À dire |
| --- | --- | --- | --- |
| 0:00 – 1:00 | — | Montrer le schéma de la section 2 | Cinq services métier, une base chacun, Kafka entre eux |
| 1:00 – 2:30 | `patient1` | **Médecins** : filtrer, ouvrir la fiche du pédiatre, voir les créneaux | Seuls les médecins vérifiés sont visibles |
| 2:30 – 4:00 | `patient1` | Réserver un créneau ; le montrer « en attente » dans **Mes rendez-vous** | `Idempotency-Key` et index unique : jamais de doublon |
| 4:00 – 5:00 | `generaliste` | **Demandes** : accepter la demande en attente des données de démo ; **Agenda** | Les transitions sont dans l'agrégat, pas dans le contrôleur |
| 5:00 – 7:00 | `generaliste`, `patient1` | **Agenda** : démarrer la consultation préparée ; le patient clique sur **Rejoindre** ; terminer | La salle n'est donnée qu'aux deux participants |
| 7:00 – 8:00 | `patient1` | Annuler le rendez-vous pris à 2:30 | Un rendez-vous confirmé s'annule jusqu'à 2 heures avant |
| 8:00 – 9:00 | `admin` | **Indicateurs**, **Comptes**, **Spécialités** | Le rôle est vérifié deux fois : passerelle et service |
| 9:00 – 10:00 | — | Montrer la CI verte, puis les limites (section 5) | Ce qui manque est connu et écrit |

**Emails : à vérifier.** Dans `dev`, aucun email ne part, car rien n'écoute Kafka dans
notification-service. N'ajouter Mailpit à la démo que si la PR 131 est fusionnée et le parcours rejoué.

**Assistant : ne pas le montrer** tant que le service est un squelette : son API répond 404.

### Si quelque chose échoue

| Problème | Solution |
| --- | --- |
| La visioconférence ne s'affiche pas (réseau, caméra) | Montrer le statut « en cours » et la règle de la fenêtre horaire |
| « Trop de tentatives » à la connexion | 5 échecs bloquent 15 minutes : prendre un autre compte |
| Un service ne répond plus | `make ps`, puis `make logs S=<service>` ; continuer sur des captures préparées |

## 4. Quinze questions probables

**1. Pourquoi des microservices ?**
Chaque domaine a ses données, son rythme et ses règles. Le prix est réel : réseau, cohérence à terme,
exploitation. Pour une équipe de deux, un monolithe modulaire aurait aussi été défendable.

**2. Pourquoi l'hexagonal pour certains services seulement ?**
Le rendez-vous porte des règles riches, qu'on veut tester sans Spring ni base. auth-service et
doctor-service restent en couches, plus simples. ArchUnit vérifie les dépendances.

**3. Comment évitez-vous deux réservations du même créneau ?**
Le handler vérifie d'abord, puis l'index unique partiel `uq_doctor_slot_active` tranche la course. Le
perdant reçoit 409 `APPT_SLOT_TAKEN`. `AppointmentFlowIT` le teste avec deux réservations simultanées.

**4. Et si le patient clique deux fois ?**
La même `Idempotency-Key` rend le même rendez-vous. La même clé avec une autre demande est refusée.

**5. Que se passe-t-il si Kafka tombe pendant une réservation ?**
L'événement est écrit dans l'outbox, dans la même transaction que le rendez-vous. Le relais le publie
quand Kafka revient. La livraison est « au moins une fois » : un consommateur ignore un `eventId` déjà traité.

**6. Pourquoi un appel REST entre rendez-vous et médecins, alors que l'ADR-28 prévoit une projection ?**
C'est un choix de délai, écrit dans les [écarts](adr/README.md#écarts-du-rendu). Conséquence : si
doctor-service est arrêté, on ne peut plus réserver. Le port `DoctorAvailabilityPort` permet de changer
d'adaptateur sans toucher au domaine.

**7. Comment sont protégés les jetons ?**
Le jeton d'accès, signé en RS256, dure 15 minutes. Le refresh token est dans un cookie `HttpOnly`,
`Secure`, `SameSite=Strict`, et change à chaque usage. Réutiliser un ancien révoque toute sa famille.

**8. Pourquoi vérifier le JWT dans chaque service, et pas seulement à la passerelle ?**
Un appel qui contourne la passerelle reste refusé. Les services lisent la clé publique par JWKS.

**9. La MFA fonctionne-t-elle ?**
Non. Les routes sensibles portent `@RequireMfa`, mais l'exigence est coupée en profil `dev`, et
l'enrôlement et la vérification TOTP ne sont pas dans `dev`. Ce sont des PR ouvertes : à vérifier.

**10. Comment protégez-vous les données de santé ?**
Le motif est chiffré en AES-GCM en base, absent des événements et des listes. Les lectures sont
tracées dans `appointment_read_audit`. Les clés sont dans `.env`, pas encore dans OpenBao. Nous ne
revendiquons aucune conformité réglementaire.

**11. Que fait l'intelligence artificielle ?**
Rien dans `dev` aujourd'hui. La conception prévoit une détection d'urgence avant tout appel au LLM,
l'anonymisation de la question et aucun diagnostic. À vérifier après fusion.

**12. Comment testez-vous ?**
Tests unitaires du domaine, tests d'intégration avec de vrais PostgreSQL et Kafka (Testcontainers),
règles ArchUnit, contrôle des contrats. Le parcours complet dans le navigateur n'est pas automatisé, et
le front n'a que deux fichiers de test.

**13. À quoi servent les contrats ?**
Les schémas JSON et OpenAPI sont écrits avant le code. La CI valide les exemples et refuse les
contre-exemples, par exemple un motif de consultation dans un événement.

**14. Le déploiement est-il automatique ?**
Non. Le workflow `cd.yml` sait construire et publier les images, mais son job `deploy` n'affiche que
des messages. Voir [devops.md](devops.md). La mise en ligne est à vérifier.

**15. Comment avez-vous utilisé des agents IA ?**
Avec un cadre écrit : `AGENTS.md`, rôles séparés (tests, développement, revue), périmètre fermé par
tâche, contrôles automatiques. L'humain relit, pousse et fusionne. Il reste responsable du code.

## 5. Limites connues

| Limite | Conséquence |
| --- | --- |
| Écoute de Kafka absente de notification-service | Aucun email envoyé depuis `dev` |
| Mailpit seul serveur d'email | Outil de développement : il capture les emails, il ne les livre pas |
| assistant-service vide | L'écran de l'assistant affiche une erreur |
| MFA non livrée | Un mot de passe suffit, même pour un administrateur |
| OpenBao coupé | Secrets dans `.env` ; clé privée de signature en clair dans la base d'auth-service |
| Clé de chiffrement absente | Le service crée une clé temporaire : données illisibles après un redémarrage |
| Réservation dépendante de doctor-service | Pas de réservation si ce service est arrêté |
| Compte médecin désactivé | doctor-service ignore l'événement : la fiche reste dans la recherche |
| Vérification d'un médecin | L'administrateur saisit l'identifiant à la main ; le commentaire de refus n'est pas gardé |
| Pas de limitation de débit à la passerelle | Seule la connexion est protégée contre les essais répétés |
| Un seul nœud Kafka et PostgreSQL | Aucune tolérance aux pannes |
| Observabilité non testée | Le profil Compose existe ; collecte des métriques à vérifier |
| Déploiement non fait | La plateforme n'est démontrée qu'en local |

## 6. Suites prévues

1. Fusionner l'écoute de Kafka, puis vérifier chaque email dans Mailpit.
2. **Remplacer Mailpit par un vrai SMTP en production** : Azure Communication Services ou Brevo.
   **Rien n'est encore configuré** : ni fournisseur choisi, ni compte, ni domaine d'envoi vérifié. L'hôte,
   le port, l'identifiant et le mot de passe devront venir de variables d'environnement.
3. Livrer l'assistant : urgence d'abord, puis orientation par LLM. À vérifier.
4. Livrer la MFA, puis remettre `tabib.security.mfa-required` à `true`.
5. Rendre le job `deploy` réel, avec un profil autre que `dev`. À vérifier.
6. Revenir à la projection des horaires (ADR-28) et aux secrets dans OpenBao (ADR-21).
7. Automatiser le parcours complet dans un navigateur.
