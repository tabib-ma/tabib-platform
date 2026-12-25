# Cycle DevOps du projet Tabib

> **Le déploiement est actif depuis le 24 décembre 2026.** Une fusion sur `main` met la VM Azure à jour,
> après approbation. Mise en place et exploitation : [deploiement.md](deploiement.md).

Le projet prépare chaque étape du cycle DevOps. Chaque étape s'appuie sur des outils
intégrés au dépôt et automatisés par GitHub Actions (`.github/workflows/`).

| Étape | Outils | Où |
| --- | --- | --- |
| Plan | GitHub Issues (modèle `tache.md`), ADR, `CONTRIBUTING.md` | `.github/`, `docs/adr/` |
| Code | Git / GitHub, EditorConfig, Spotless, Checkstyle, commitlint | dépôt |
| Build | Maven (`mvnw`), Docker multi-étapes, Node / npm (frontend) | `*/Dockerfile` |
| Test | JUnit 5, Mockito, ArchUnit, Testcontainers, JaCoCo (80 %), Vitest | `*/src/test`, `frontend` |
| Release | GitHub Actions (CD), images Docker sur GHCR, versionnées par SHA | `cd.yml` |
| Deploy | VM Azure, Docker Compose (`docker-compose.prod.yml`), environnement `production`, OIDC | `infrastructure/deploy/` |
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
(`ghcr.io/tabib-ma/tabib-<service>`), étiquetées par SHA court et `latest`.

Job `deploy` : rattaché à l'environnement `production`, il attend l'approbation du responsable. Il se
connecte ensuite à Azure par OIDC, sans mot de passe enregistré, et lance `infrastructure/deploy/deploy.sh`
sur la VM. Le script contrôle `.env`, télécharge les images, attend que chaque service soit sain, puis teste
le site en HTTPS. En cas d'échec, il remet la dernière version qui marchait.

### Constats du premier déploiement

- **Registre GHCR.** La création des neuf packages a été refusée par moments ; relancer le job a suffi. Les
  packages sont privés : la VM les lit avec un jeton `read:packages`.
- **Sujet OIDC.** GitHub y ajoute les numéros de l'organisation et du dépôt. Si Azure répond
  `AADSTS700213`, recopier le sujet du message d'erreur dans l'identité fédérée.
