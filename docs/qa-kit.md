# Kit QA — plateforme de téléconsultation

Copiez le contenu de ce dossier à la racine du dépôt.

| Fichier | Rôle |
| --- | --- |
| `CONTRIBUTING.md` | Règles obligatoires : branches, commits, PR, nommage |
| `lefthook.yml` | Hooks Git locaux : pre-commit, commit-msg, pre-push |
| `commitlint.config.cjs` | Format des messages de commit et des titres de PR |
| `package.json` | Installe lefthook et commitlint |
| `.gitleaks.toml` | Détection de secrets (règles par défaut + projet) |
| `scripts/check-branch-name.sh` | Vérification du nom de branche |
| `.github/workflows/qa.yml` | QA sur GitHub à chaque push et chaque PR |
| `.github/pull_request_template.md` | Modèle de PR |
| `.github/CODEOWNERS` | Relecteurs obligatoires (mettre vos logins) |
| `scripts/protect-main.sh` | Protection de `main` : seul le responsable fusionne |
| `config/checkstyle/checkstyle.xml` | Règles de nommage Java |
| `templates/pom-qa-plugins.xml` | Spotless, Checkstyle, Surefire, Failsafe, JaCoCo |
| `templates/ArchitectureRulesTest.java` | Règles ArchUnit (dépendances et nommage) |
| `templates/StabilityMetricsTest.java` | Métriques Ca, Ce, I, A, D + principes SDP et SAP, à chaque build |
| `templates/eslint-naming.md` | Règles de nommage du front |
| `Makefile` | Commandes du projet : `make prereqs`, `make setup`, `make qa`, `make up`… |
| `scripts/check-prereqs.sh` | Vérifie Java 25, Node 22, Docker, Compose, gitleaks, make, gh |
| `.editorconfig`, `.gitignore` | Hygiène commune |

## Mise en route

1. Copier les fichiers, remplacer `@OWNER_LOGIN` et `@TEAMMATE_LOGIN` dans `CODEOWNERS`.
2. Ajouter les plugins de `templates/pom-qa-plugins.xml` au pom parent et `ArchitectureRulesTest` dans chaque service.
3. Sur chaque poste : `make prereqs`, installer ce qui manque, puis `make setup`.
4. Pousser une première fois sur une branche pour que les contrôles existent, puis lancer
   `make protect-main REPO=<owner>/<repo>` (compte administrateur).
5. Facultatif : créer le secret `SONAR_TOKEN` et la variable `SONAR_HOST_URL` (SonarQube Cloud gratuit pour un dépôt public).
