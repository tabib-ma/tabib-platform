# Intégration, contrats et infrastructure

Comment les morceaux écrits en parallèle se rejoignent sans casser `dev`, et comment `main` reste stable.

## 1. Les contrats

`contracts/` est figé pour le développement. Un contrat ne change que dans ces cas :

| Cas | Procédure |
| --- | --- |
| Un champ manque pour une fiche | PR `feat(contracts)` seule : schéma, exemple valide, contre-exemple si utile, mise à jour de l'OpenAPI ou de l'AsyncAPI. Relue par les deux. Fusionnée **avant** la tâche qui en a besoin. |
| Ajout compatible à un événement | Même `eventVersion`. Les consommateurs ignorent les champs inconnus. |
| Changement incompatible | `eventVersion + 1`, titre `feat(contracts)!:` et pied `BREAKING CHANGE:`. Producteur et consommateurs adaptés dans des tâches suivantes, avec une période où les deux versions sont acceptées. |
| Nouveau code d'erreur | Ajout dans `contracts/errors/<service>-errors.json`, puis dans l'enum `<Service>ErrorCode` (le test `ContractConformityTest` du service vérifie l'alignement). |

Règles qui ne bougent pas :

- Le code suit les contrats, jamais l'inverse. Un agent ne modifie jamais `contracts/` (vérifié par le verrou).
- Chaque classe d'échange cite son contrat ; chaque DTO et événement a un test de conformité (outil ST-05).
- `npm run contracts` est vert à chaque commit qui touche `contracts/` (hook) et à chaque push (CI).

## 2. Ordre de fusion

1. **Une PR à la fois, base `dev`.** Jamais de PR dont la base est une branche de tâche. Seule la PR de livraison vise `main`.
2. **Les dépendances d'abord**, dans l'ordre de `backlog.md`. Une PR dont une dépendance n'est pas
   fusionnée attend, même verte.
3. **Contrats avant code.** Une PR `feat(contracts)` passe avant toute PR qui l'utilise.
4. **Branche à jour.** Si `dev` a avancé, le pilote fusionne `origin/dev` dans sa branche
   (pas de rebase d'une branche publiée, pas de force-push), relance `make qa-fast`, pousse.
5. **Squash and merge** dans `dev` par Oumar ; la branche est supprimée automatiquement.
6. **Livraison** : quand `dev` est verte et que le parcours prévu marche, Oumar ouvre la PR
   `dev → main` et la fusionne avec un **commit de fusion**, puis pose un tag (`guide-responsable.md`).
   `main` n'est jamais réécrite ni corrigée directement : une démo se fait sur `main` ou sur un tag.

## 3. Après chaque fusion

| Qui | Quoi |
| --- | --- |
| Oumar | Si un service a changé : `make up`, vérifier que tous les conteneurs sont sains (`make ps`). Mettre à jour le statut dans `backlog.md`. Fermer l'issue. |
| Chaque pilote dont une branche est ouverte | `git fetch && git merge origin/dev` sur sa branche, puis `make qa-fast`. |
| Si `dev` est rouge | Tout s'arrête. La PR fautive est annulée (`git revert` par PR) ou corrigée en priorité par son auteur. |

Une fois par semaine, et avant chaque démo, Oumar lance le parcours de bout en bout (E2E-01 dès qu'il existe).

## 4. Environnements

| Environnement | Commande | Contenu | Usage |
| --- | --- | --- | --- |
| Tests unitaires | `make test` | JVM seule, sans conteneur | Chaque commit |
| Tests d'intégration | `make it` | Testcontainers (Postgres, Kafka) | N2, N3, avant la PR |
| Local `core` | `make up` | Postgres, Kafka, Valkey, OpenBao, Mailpit, config, discovery, services, gateway, front | Démo, vérification après fusion |
| Local complet | `make up-all` | `core` + observabilité (Zipkin, Prometheus, Loki, Alloy, Grafana) + IA | Diagnostic, démo technique |

Les emails partent dans Mailpit, jamais vers une vraie boîte. L'IA utilise la configuration du
profil `ai` ; aucune donnée de santé réelle n'est envoyée à une API externe (ADR-23).

## 5. Configuration et secrets

| Élément | Où | Qui le modifie |
| --- | --- | --- |
| Configuration non secrète des services | `config-repo/` | Oumar (CODEOWNERS) ; une fiche peut demander un ajout. |
| Variables locales | `.env` copié depuis `.env.example`, **jamais commité** | Chacun sur son poste ; `.env.example` par Oumar. |
| Secrets (clés JWT, mots de passe de base, clés d'API) | OpenBao | Oumar seul. |
| Topics Kafka | `infrastructure/kafka/create-topics.sh`, aligné sur `contracts/asyncapi/` | Fiche IN-04 ; tout nouveau topic passe d'abord par l'AsyncAPI. |
| Schémas de base | Migrations Flyway dans chaque service | La fiche de la tâche ; une migration fusionnée ne se modifie plus, on en ajoute une. |

Un secret trouvé dans un commit : on le considère compromis. Oumar le révoque et le remplace,
puis on nettoie ; gitleaks bloque déjà ces commits en local et en CI.

## 6. CI et règles de branche

- `.github/`, `scripts/`, `lefthook.yml`, `commitlint.config.cjs`, `Makefile` : Oumar seul, par PR `ci(...)`.
- Les six contrôles exigés sur `dev` et `main` ne se contournent pas. La case « bypass » ne couvre que la revue.
- Un contrôle qui échoue à tort se corrige dans une PR `fix(ci)` dédiée, jamais en le désactivant
  dans la PR d'une fonctionnalité.
