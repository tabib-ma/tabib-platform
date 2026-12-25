# Soutenance Tabib

**Tabib : conception et réalisation d'une plateforme de téléconsultation et de gestion de rendez-vous
médicaux, assistée par intelligence artificielle, en architecture microservices.**

Document mis à jour le 25 décembre 2026. Le code fait foi. Démonstration en ligne :
<https://tabib-ma-18207.spaincentral.cloudapp.azure.com> (données fictives seulement).
**« À vérifier »** signale ce qui n'a pas encore été essayé en conditions réelles.

## 1. Présentation

Tabib est une plateforme de téléconsultation. Un patient décrit son besoin à un assistant, trouve un
médecin vérifié, réserve un créneau, puis rejoint une visioconférence. Le médecin gère ses horaires et ses demandes.
L'administrateur vérifie les médecins, gère les comptes et les spécialités, et lit les chiffres.

| Élément | Choix |
| --- | --- |
| Backend | Java 25, Spring Boot 4.2, Spring Cloud ; un module Maven par service |
| Front | React, Vite, TypeScript |
| Données | PostgreSQL, une base par service ; migrations Flyway |
| Messages | Kafka, enveloppe d'événement commune, outbox transactionnelle |
| Sécurité | JWT RS256, contrôlé par la passerelle et par chaque service |
| Qualité | Contrats JSON, ArchUnit, Testcontainers, couverture JaCoCo, Trivy, Semgrep, gitleaks |

État des services :

| Service | État |
| --- | --- |
| auth-service | Inscription, connexion, rotation des refresh tokens, administration des comptes. Pas de MFA. |
| doctor-service | Recherche, fiche, horaires, absences, créneaux, vérification, spécialités |
| appointment-service | Réservation, décision, annulation, téléconsultation, rappels, absences, statistiques |
| notification-service | Écoute de Kafka, emails de rendez-vous et rappels : vrai SMTP en ligne, Mailpit en local |
| assistant-service | Urgence par mots-clés, puis orientation vers une spécialité par un LLM |

## 2. Schéma des services

```mermaid
flowchart LR
  U[Navigateur] -->|HTTPS| C[Caddy<br/>en ligne seulement]
  C --> F[frontend<br/>React servi par nginx]
  F -->|/api| G[api-gateway<br/>JWT, rôles, CORS]
  G --> A[auth-service]
  G --> D[doctor-service]
  G --> R[appointment-service]
  G --> S[assistant-service]
  R -->|REST : créneaux, nom du médecin| D
  A -->|outbox : user-events| K[(Kafka)]
  R -->|outbox : appointment-events| K
  K -->|user-events| D
  K -->|user-events, appointment-events| N[notification-service]
  N -->|SMTP| M[Gmail en ligne<br/>Mailpit en local]
  U -->|visioconférence| J[Jitsi Meet]
  S -->|spécialités, médecins vérifiés| D
  S -->|question anonymisée| L[LLM externe]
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

1. Ouvrir le site en ligne. Garder la version locale prête en secours : `make up`, puis `make demo-data`
   (voir le [README](../README.md)).
2. Ouvrir trois navigateurs ou profils : un patient, le médecin `medecin_2 CARDIOLOGIE`, un administrateur.
   Une seule session est possible par navigateur.
3. **Préparer la téléconsultation.** Elle ne démarre que de 10 minutes avant à 30 minutes après l'heure
   prévue : réserver et accepter à l'avance un créneau qui tombe pendant le passage.
4. Connecter le compte Google du médecin à Jitsi. Essayer la caméra sur le réseau de la salle.
5. Répéter tout le parcours, et filmer une répétition réussie.

### Déroulé

| Temps | Compte | Action | À dire |
| --- | --- | --- | --- |
| 0:00 – 1:00 | — | Montrer le schéma de la section 2 | Cinq services métier, une base chacun, Kafka entre eux |
| 1:00 – 2:30 | Patient | **Assistant** : « j'ai des palpitations depuis deux jours » | L'IA oriente vers une spécialité, sans diagnostic ; les médecins viennent de la base, jamais du LLM |
| 2:30 – 3:00 | Patient | **Assistant** : « j'ai une forte douleur à la poitrine » | L'urgence est détectée avant tout appel à l'IA |
| 3:00 – 4:00 | Patient | Réserver un créneau ; le montrer « en attente » | `Idempotency-Key` et index unique : jamais de doublon |
| 4:00 – 5:00 | Médecin | **Demandes** : accepter ; montrer l'email reçu par le patient | Événement Kafka, puis email : les services restent découplés |
| 5:00 – 7:00 | Médecin, patient | **Agenda** : démarrer la consultation préparée ; le patient clique sur **Rejoindre** ; terminer | La salle n'est donnée qu'aux deux participants |
| 7:00 – 8:00 | Admin | **Vérification des médecins**, **Indicateurs**, **Comptes** | Personne ne se déclare médecin seul ; le rôle est vérifié deux fois |
| 8:00 – 9:00 | — | Montrer `cd.yml` sur GitHub et l'approbation | Fusion, images, approbation, mise en ligne, contrôle de santé, retour arrière |
| 9:00 – 10:00 | — | Montrer la CI verte, puis les limites (section 5) | Ce qui manque est connu et écrit |

### Si quelque chose échoue

| Problème | Solution |
| --- | --- |
| La visioconférence ne s'affiche pas (réseau, caméra) | Ouvrir la salle dans un nouvel onglet, ou montrer la répétition filmée |
| Le site en ligne ne répond plus | Passer sur la version locale |
| L'assistant répond « indisponible » | LLM en panne ou quota atteint : montrer l'urgence, qui marche sans IA |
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
l'enrôlement et la vérification TOTP ne sont pas livrés. C'est la première suite prévue.

**10. Comment protégez-vous les données de santé ?**
Le motif est chiffré en AES-GCM en base, absent des événements et des listes. Les lectures sont
tracées dans `appointment_read_audit`. Les clés sont dans `.env`, pas encore dans OpenBao. Nous ne
revendiquons aucune conformité réglementaire.

**11. Que fait l'intelligence artificielle, et est-ce un agent ?**
Elle propose une spécialité, et c'est tout. L'urgence est détectée avant, par des règles. La question est
anonymisée, le LLM choisit dans la liste des spécialités actives, puis un filtre retire tout diagnostic.
Ce n'est pas un agent autonome : il ne réserve rien et n'enchaîne aucune action. En santé, c'est voulu.

**12. Comment testez-vous ?**
Tests unitaires du domaine, tests d'intégration avec de vrais PostgreSQL et Kafka (Testcontainers),
règles ArchUnit, contrôle des contrats. Le front a ses propres tests (Vitest). Le
parcours complet dans le navigateur se vérifie encore à la main.

**13. À quoi servent les contrats ?**
Les schémas JSON et OpenAPI sont écrits avant le code. La CI valide les exemples et refuse les
contre-exemples, par exemple un motif de consultation dans un événement.

**14. Le déploiement est-il automatique ?**
Oui, après approbation. Une fusion sur `main` construit les images, attend l'accord du responsable, puis
met à jour la VM Azure. GitHub s'y connecte par OIDC, sans mot de passe. Si un service n'est pas sain, la
version précédente revient. Voir [deploiement.md](deploiement.md).

**15. Comment avez-vous utilisé des agents IA ?**
Avec un cadre écrit : `AGENTS.md`, rôles séparés (tests, développement, revue), périmètre fermé par
tâche, contrôles automatiques. L'humain relit, pousse et fusionne. Il reste responsable du code.

## 5. Limites connues

| Limite | Conséquence |
| --- | --- |
| Emails envoyés par un compte Gmail | Nombre d'envois limité ; un domaine d'envoi vérifié serait nécessaire |
| Assistant dépendant d'un LLM externe | Sans lui, réponse 503 ; un nom que rien n'annonce peut échapper à l'anonymisation |
| Visioconférence sur meet.jit.si | Le médecin doit avoir un compte Google ou GitHub ; pas de serveur à nous |
| MFA non livrée | Un mot de passe suffit, même pour un administrateur |
| OpenBao coupé | Secrets dans `.env` ; clé privée de signature en clair dans la base d'auth-service |
| Clé de chiffrement absente | Le service crée une clé temporaire : données illisibles après un redémarrage |
| Réservation dépendante de doctor-service | Pas de réservation si ce service est arrêté |
| Compte médecin désactivé | doctor-service ignore l'événement : la fiche reste dans la recherche |
| Vérification d'un médecin | Le numéro d'inscription est contrôlé à l'œil ; le commentaire de refus n'est pas gardé |
| Pas de limitation de débit à la passerelle | Seule la connexion est protégée contre les essais répétés |
| Une seule VM, un seul nœud Kafka et PostgreSQL | Aucune tolérance aux pannes, pas de sauvegarde automatique |
| Un seul environnement en ligne | Pas de préproduction : le quota étudiant limite les machines |
| Valkey déployé mais pas utilisé | Aucun cache pour l'instant |
| Observabilité non testée | Le profil Compose existe ; collecte des métriques à vérifier |
| Profil `dev` en ligne | Convient à une démonstration, pas à de vrais patients |

## 6. Suites prévues

1. Livrer la MFA, puis remettre `tabib.security.mfa-required` à `true`, avec un profil `prod`.
2. Ajouter une préproduction : même `deploy.sh`, mêmes images, une deuxième VM.
3. Passer aux services gérés : base PostgreSQL avec sauvegardes, Azure Key Vault, Azure Communication
   Services avec un domaine d'envoi vérifié.
4. Revenir à la projection des horaires (ADR-28) et aux secrets dans OpenBao (ADR-21).
5. Automatiser le parcours complet dans un navigateur.
