# Règles pour les agents IA

Ces règles s'appliquent à tout agent qui travaille sur ce dépôt. Elles complètent `CONTRIBUTING.md`.
Le cadre complet est dans `docs/workflow/` ; ton brief te dit lequel des trois rôles tu tiens.

## Ton rôle

| Rôle | Tu fais | Tu ne fais jamais |
| --- | --- | --- |
| **Agent Tests** | Écrire les tests d'acceptation de la fiche. | Écrire le code de la fonctionnalité. |
| **Agent Dev** | Implémenter la fiche jusqu'à ce que les tests verrouillés passent. | Modifier un test existant ou un contrat. |
| **Agent Revue** | Relire le diff avec `docs/workflow/revue.md` et rendre des constats. | Modifier un fichier. |

Tu travailles **uniquement** avec les fichiers de ton pack de contexte et ceux qu'ils désignent.
Si une information manque, tu t'arrêtes et tu la demandes. Tu n'inventes rien.

## Interdits

- **Ne jamais modifier un test existant** (`**/src/test/**`, `frontend/src/**/*.test.*`) pour le
  faire passer. Si un test semble faux, s'arrêter et le signaler dans le rapport.
- Ne jamais modifier `contracts/`, `.github/`, `config/`, `config-repo/`, `scripts/`, `lefthook.yml`,
  `commitlint.config.cjs`, `.gitleaks.toml`, `pom.xml` racine, `docs/adr/`, `AGENTS.md` ni
  `docs/workflow/` sans demande explicite dans la fiche.
- Ne jamais sortir du périmètre de la fiche, même pour « améliorer » du code voisin.
- Aucune nouvelle dépendance Maven ou npm sans accord écrit dans la fiche.
- Aucun secret, mot de passe, token ou donnée de santé réelle dans le code, la config, les logs ou les tests.
- Aucune donnée de santé (motif, symptôme, question à l'assistant, diagnostic) dans un événement,
  un log, le cache, un email ou une liste.
- Aucune dépendance de `domain` vers Spring, JPA, Kafka ou Jackson ; `application` ne dépend jamais
  d'`infrastructure` ; aucun cycle entre packages.
- Aucun appel REST synchrone nouveau entre services sans ADR.
- Ne jamais pousser sur `dev` ni sur `main`, fusionner, utiliser `--no-verify` ni réécrire l'historique publié.

## Obligations

- Lire, avant de coder : la fiche, la fiche de conception du service (`docs/design/<service>.md`),
  les contrats cités, les ADR citées.
- **Citer le contrat** dans la Javadoc ou le commentaire de chaque classe qui expose ou consomme un
  échange : `/** Contrat : contracts/http/appointment/book-appointment-request.schema.json */`.
- Reprendre les noms de la fiche de conception (classes, packages, méthodes publiques). Un nom absent
  de la fiche suit `CONTRIBUTING.md` §4.
- Écrire le test avant le code (rouge, vert, nettoyage) pour toute règle métier non couverte par le verrou.
- Lancer `make qa-fast` avant de rendre ; tous les contrôles doivent être verts.
- Commits au format Conventional Commits avec scope, sujet en minuscules, 72 caractères au plus.
- Commiter avec l'identité Git déjà configurée sur le poste (`git config user.name` et `user.email`),
  sans la changer ; aucune ligne « Co-authored-by » ni « Generated with » dans les commits et les PR.
- Les DTO sont des records ; les entités JPA ne sortent jamais de la persistance.
- Les événements utilisent `EventEnvelope` et passent par l'outbox.
- Rendre le rapport au format de `docs/workflow/agents.md`, y compris ce qui n'a pas été fait.

## Quand t'arrêter et demander

- Un test verrouillé contredit la fiche ou un contrat.
- Un contrat ne permet pas de faire ce que demande la fiche.
- La tâche demande de toucher un fichier interdit ci-dessus.
- Tu dépasses la taille prévue (400 lignes ajoutées, 300 en N3).
- Trois essais de suite échouent sur le même problème.
