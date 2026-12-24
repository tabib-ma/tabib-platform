# Cycle DevOps du projet Tabib

Le projet couvre le cycle DevOps de bout en bout. Chaque étape s'appuie sur des outils
intégrés au dépôt et automatisés par GitHub Actions (`.github/workflows/`).

| Étape | Outils | Où |
| --- | --- | --- |
| Plan | GitHub Issues (modèle `tache.md`), ADR, `CONTRIBUTING.md` | `.github/`, `docs/adr/` |
| Code | Git / GitHub, EditorConfig, Spotless, Checkstyle, commitlint | dépôt |
| Build | Maven (`mvnw`), Docker multi-étapes, Node / npm (frontend) | `*/Dockerfile` |
| Test | JUnit 5, Mockito, ArchUnit, Testcontainers, JaCoCo (80 %), Vitest | `*/src/test`, `frontend` |
| Release | GitHub Actions (CD), images Docker sur GHCR, versionnées par SHA | `cd.yml` |
| Deploy | Docker Compose (`docker-compose.prod.yml`), environnement `production` | `infrastructure/` |
| Operate | Spring Cloud Config, Eureka, OpenBao, Valkey | `infrastructure/`, `config-repo/` |
| Monitor | Prometheus, Grafana, Loki, Zipkin, actuator `/health` | `infrastructure/observability/` |
| Sécurité (transverse) | Gitleaks, Trivy (dépendances + configuration), Semgrep | `qa.yml` |

## Intégration continue (`qa.yml`)

Déclenchée à chaque push et sur les PR vers `dev` et `main`. Jobs : conventions,
secrets (Gitleaks), backend (Spotless, Checkstyle, `mvnw verify` : tests + ArchUnit +
intégration Testcontainers + couverture 80 %), frontend (lint, typecheck, tests, build),
security (Trivy, Semgrep), quality. Le pipeline s'arrête au premier contrôle qui échoue.

## Livraison et déploiement continus (`cd.yml`)

Déclenché à la fusion sur `main` (et manuellement). Job `images` : construit les jars,
puis construit et publie les images Docker de chaque service sur GHCR
(`ghcr.io/tabib-ma/tabib-<service>`), étiquetées par SHA court et `latest`. Job `deploy` :
gardé par l'environnement `production` (approbation manuelle), déploie la pile à partir
des images publiées via `docker-compose.prod.yml`.

### Activer le déploiement

1. Créer l'environnement `production` dans les paramètres du dépôt (approbateurs requis).
2. Fournir un runner relié au serveur (self-hosted) ou des secrets SSH.
3. Décommenter les commandes `docker compose ... pull / up -d` dans le job `deploy`.
