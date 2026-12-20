# Tabib — plateforme de téléconsultation

Monorepo : microservices Spring Boot 4.2, Spring Cloud 2026.0, Kafka, PostgreSQL, React.

| Dossier | Rôle |
| --- | --- |
| `platform-starter/` | Socle technique partagé (ADR-17) |
| `discovery-server/`, `config-server/`, `api-gateway/` | Infrastructure Spring Cloud |
| `auth-service/`, `doctor-service/` | Services en couches |
| `appointment-service/`, `notification-service/`, `assistant-service/` | Services hexagonaux |
| `frontend/` | React + Vite + TypeScript |
| `config-repo/` | Configuration servie par le Config Server |
| `contracts/` | Contrats OpenAPI et AsyncAPI |
| `infrastructure/` | Docker Compose, Kafka, PostgreSQL, observabilité |
| `docs/adr/` | Décisions d'architecture |

## Démarrer

```bash
make prereqs     # vérifie Java 25, Node 22, Docker, gitleaks
make setup       # hooks Git, dépendances du front
make qa-fast     # contrôles rapides avant un push
cp .env.example .env   # puis remplir les valeurs
make up          # plateforme (profil core)
```

Règles de contribution : `CONTRIBUTING.md`. Règles pour les agents IA : `AGENTS.md`.

