# Règles de contribution — obligatoires

Ces règles sont vérifiées automatiquement : en local à chaque commit et à chaque push (lefthook), puis sur GitHub à chaque push (workflow `qa`). Un push qui ne les respecte pas est refusé. Seul le responsable des fusions fusionne dans `dev` et dans `main`.

## 1. Branches

Deux branches permanentes, protégées :

| Branche | Rôle | Reçoit | Fusion |
| --- | --- | --- | --- |
| `dev` | Intégration (branche par défaut). Peut être instable quelques heures. | Les PR des branches de tâche | **Squash and merge** |
| `main` | Version stable, démontrable, taguée (`v0.1`, `v1.0`…). | Uniquement la PR de livraison `dev → main` | **Create a merge commit** |

```
feat/… ─┐
fix/…  ─┼─ PR (squash) ─▶ dev ─ PR de livraison (commit de fusion) ─▶ main ─▶ tag
docs/… ─┘
```

Une branche par sujet, courte (quelques jours au plus), créée depuis `dev` à jour.

```
<type>/<scope>-<description-en-kebab-case>
```

| type | Usage |
| --- | --- |
| `feat` | Nouvelle fonctionnalité |
| `fix` | Correction de bug |
| `refactor` | Restructuration sans changement de comportement |
| `test` | Ajout ou correction de tests |
| `docs` | Documentation, ADR |
| `ci` | Workflow, hooks, outillage |
| `chore` | Dépendances, configuration |
| `perf` | Performance |

Scopes autorisés : `gateway`, `discovery`, `config` (config-server et config-repo), `auth`, `doctor`, `appointment`, `notification`, `assistant`, `starter`, `frontend`, `infra`, `contracts`, `docs`, `ci`.

Exemples : `feat/appointment-reservation-idempotente`, `fix/auth-rotation-refresh-token`, `ci/qa-trivy-images`.

Interdit : pousser directement sur `dev` ou `main`, ouvrir une PR vers `main` depuis une autre branche que `dev`, noms en majuscules, espaces, accents.

## 2. Commits — Conventional Commits

```
<type>(<scope>): <sujet>

<corps : pourquoi ce changement, facultatif>

Refs: #<numéro d'issue>
BREAKING CHANGE: <description>   ← seulement si le contrat change de façon incompatible
```

Règles :
- `type` et `scope` dans les listes ci-dessus ; scope obligatoire.
- Sujet en minuscules, à l'impératif, sans point final, 72 caractères au plus. Exemple : `feat(appointment): ajouter la contrainte unique sur le créneau`.
- Un commit = un changement cohérent qui compile et passe les tests.
- Changement incompatible d'un contrat : `!` après le scope (`feat(contracts)!: …`) et pied `BREAKING CHANGE:`.
- Jamais de secret, de mot de passe, de donnée de santé réelle ni de fichier `.env` dans un commit.

## 3. Pull requests

- Titre au format Conventional Commits : c'est lui qui devient le message du commit de fusion (squash).
- Une PR = un sujet. Cible : moins de 400 lignes ajoutées (avertissement au-delà, refus au-delà de 800 ; les suppressions et les fichiers générés ne comptent pas).
- Le modèle de PR est rempli entièrement (contexte, changements, tests, captures si interface, checklist).
- Tous les contrôles du workflow `qa` sont verts.
- Une PR qui modifie `contracts/` doit être relue par les deux membres.
- Fusion uniquement par le responsable des fusions, en **squash merge**. La branche est supprimée après fusion.
- Les conversations de revue doivent être résolues avant la fusion.

## 4. Nommage du code

### Java

| Élément | Règle | Exemple |
| --- | --- | --- |
| Package | `com.teleconsult.<service>.<couche>…`, minuscules | `com.teleconsult.appointment.domain.model` |
| Classe, record, interface | PascalCase, nom métier | `Appointment`, `TimeSlot` |
| Commande / requête | `…Command` / `Get…Query` (records) | `BookAppointmentCommand` |
| Handler | `…Handler` dans `application` | `BookAppointmentHandler` |
| Port sortant | Interface, rôle métier, dans `domain.port.out` | `VideoRoomPort` |
| Adaptateur | `<Technologie><Port>Adapter` dans `infrastructure` | `JitsiVideoRoomAdapter` |
| Contrôleur | `…Controller` dans `infrastructure.web` ou `…web` | `AppointmentController` |
| DTO | Records `…Request`, `…Response`, `…View` | `BookAppointmentRequest` |
| Entité JPA (hexagonal) | `…JpaEntity` dans `infrastructure.persistence` | `AppointmentJpaEntity` |
| Événement | Fait au passé | `AppointmentConfirmed` |
| Exception | `…Exception`, une par service avec un code par cas | `AppointmentException` + `AppointmentErrorCode.SLOT_TAKEN` |
| Méthode, variable | camelCase, verbe pour les méthodes | `confirmBy(doctorId)` |
| Constante | UPPER_SNAKE_CASE | `MAX_PAGE_SIZE` |
| Test unitaire / intégration | `…Test` / `…IT` | `BookingRuleChainTest` |

Formatage : google-java-format (Spotless). Pas d'import `*`. Pas de nom abrégé obscur.

### Base de données et messagerie

| Élément | Règle | Exemple |
| --- | --- | --- |
| Table | snake_case, pluriel | `appointment_status_history` |
| Colonne | snake_case | `start_at` |
| Index / contrainte | `idx_…`, `uq_…`, `fk_…`, `ck_…` | `uq_doctor_slot_active` |
| Migration Flyway | `V<n>__<description>.sql` | `V3__add_outbox.sql` |
| Topic | `<entité>-events`, DLQ `<topic>.dlq` | `appointment-events.dlq` |
| Type d'événement | UPPER_SNAKE_CASE | `APPOINTMENT_CONFIRMED` |
| Code d'erreur | `<SERVICE>_<CAUSE>` | `APPT_SLOT_TAKEN` |

### REST

- Ressources au pluriel, en kebab-case : `/api/appointments/{id}/booked-slots`.
- Actions métier en sous-ressource avec PATCH ou POST : `/api/appointments/{id}/confirm`.
- Champs JSON en camelCase ; dates en ISO 8601.

### Front (TypeScript)

| Élément | Règle | Exemple |
| --- | --- | --- |
| Composant | PascalCase, un par fichier `.tsx` | `BookingForm.tsx` |
| Hook | `use…` | `useBookAppointment` |
| Fonction, variable | camelCase | `formatSlot` |
| Type, interface | PascalCase, sans préfixe `I` | `AppointmentView` |
| Dossier de feature | kebab-case | `doctor-space/` |
| Constante | UPPER_SNAKE_CASE | `API_BASE_PATH` |

## 5. Ce qui est vérifié, et où

| Contrôle | Local (lefthook) | GitHub (workflow `qa`) |
| --- | --- | --- |
| Secrets (gitleaks) | pre-commit, fichiers indexés | tout l'historique poussé |
| Message de commit (commitlint) | commit-msg | tous les commits poussés + titre de PR |
| Nom de branche | pre-push | à chaque push |
| Formatage Java (Spotless) et nommage (Checkstyle) | pre-commit | oui |
| Lint et types du front (ESLint, tsc) | pre-commit | oui |
| Tests unitaires + règles d'architecture (ArchUnit) | pre-push | oui |
| Tests d'intégration (Testcontainers) | — | oui |
| Couverture (JaCoCo ≥ 80 % domaine et application) | — | oui |
| Dépendances vulnérables (Trivy) | — | oui |
| Analyse de code sécurité (Semgrep) | — | oui |
| Qualité (SonarQube) | — | oui, si `SONAR_TOKEN` est défini |
| Images Docker vulnérables (Trivy) | — | sur les PR vers `main` |
| Taille de la PR | — | sur les PR |

Les hooks locaux peuvent être contournés avec `--no-verify` : c'est interdit, et de toute façon GitHub refera tous les contrôles.

## 6. Prérequis et installation (une fois par poste)

| Outil | Version minimale |
| --- | --- |
| Git | 2.x |
| JDK (Temurin) | 25 |
| Node.js / npm | 22 / 10 |
| Docker + Docker Compose | 24 / v2 |
| gitleaks | 8.x |
| make | 3.x (Windows : Git Bash ou WSL) |
| GitHub CLI `gh` | 2.x, pour le responsable des fusions |

```bash
make prereqs   # vérifie les outils
make setup     # installe commitlint et lefthook, active les hooks
make qa-fast   # avant chaque push : branche, secrets, lint, tests unitaires
make qa        # tous les contrôles de la CI, en local
```
