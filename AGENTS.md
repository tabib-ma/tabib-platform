# Règles pour les agents IA

Ces règles s'appliquent à tout agent qui modifie ce dépôt. Elles complètent `CONTRIBUTING.md`.

## Interdits

- **Ne jamais modifier un test existant** (`**/src/test/**`, `frontend/src/**/*.test.*`) pour le faire passer.
  Si un test semble faux, s'arrêter et le signaler dans la PR.
- Ne jamais modifier `.github/`, `config/`, `lefthook.yml`, `commitlint.config.cjs`, `.gitleaks.toml`,
  `docs/adr/` ni `contracts/` sans demande explicite.
- Aucun secret, mot de passe, token ou donnée de santé réelle dans le code, la config, les logs ou les tests.
- Aucune dépendance de `domain` vers Spring, JPA, Kafka ou Jackson ; `application` ne dépend jamais
  d'`infrastructure` ; aucun cycle entre packages.
- Aucun appel REST synchrone nouveau entre services sans ADR.

## Obligations

- Lire l'ADR et la section du document d'architecture du service avant de coder.
- Écrire le test avant le code (rouge, vert, nettoyage) pour toute règle métier.
- Respecter le nommage de `CONTRIBUTING.md` §4 et les packages existants (voir `package-info.java`).
- Lancer `make qa-fast` avant chaque push ; tous les contrôles doivent être verts.
- Une PR = une tâche, moins de 400 lignes, titre au format Conventional Commits avec scope.
- Les DTO sont des records ; les entités JPA ne sortent jamais de la persistance.
- Les événements utilisent `EventEnvelope` et passent par l'outbox.

