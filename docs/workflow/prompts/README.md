# Prompts prêts à l'emploi

Un prompt par tâche du [plan de rendu](../plan-rendu.md), **dans l'ordre où il faut les lancer**.
Ce sont les briefs de [agents.md](../agents.md) déjà remplis : l'agent lit lui-même les fichiers cités.

| Fichier | Pour |
| --- | --- |
| [aubed.md](aubed.md) | Aubed : doctor, notification, front, infra de démo |
| [oumar.md](oumar.md) | Oumar : starter, auth, gateway, appointment, assistant, bout en bout |

## Comment s'en servir

1. **Ouvrir l'issue** « Tâche » avec l'identifiant et le titre du prompt, et y coller le bloc
   « Critères » du prompt.
2. **Créer un dossier de travail** pour la tâche, depuis `dev` à jour :
   ```bash
   git fetch origin
   git worktree add ../tabib-<id> -b <branche du prompt> origin/dev
   cd ../tabib-<id>
   ```
3. **Ouvrir une session d'agent neuve** dans ce dossier et coller le prompt **en entier**.
4. **Tâche N3** : trois sessions séparées, dans l'ordre Tests → (relecture + verrou par un humain) → Dev → Revue.
   **Tâche N1** : une session Dev ; la revue par agent (prompt « Revue générique » ci-dessous) est conseillée.
5. **Vérifier soi-même** : `make qa-fast` (et `make locked-tests LOCK=<sha>`, `make it` en N3).
6. **Pousser et ouvrir la PR vers `dev`** avec le modèle (Niveau, Verrou, Refs, rapports).
7. Après la fusion : `git worktree remove ../tabib-<id>`.

## Ce qu'on ne fait jamais avec ces prompts

- Supprimer une règle du prompt « pour aller plus vite ».
- Réutiliser la session d'une autre tâche ou d'un autre rôle.
- Accepter un rapport sans le tableau « critère → test ».

## Revue générique (toute tâche N1)

```text
Rôle : Agent Revue. Applique AGENTS.md. Tu ne modifies AUCUN fichier.
Tâche : <ID> — <titre>. Niveau : N1.
Lis : AGENTS.md, CONTRIBUTING.md §4, docs/workflow/revue.md, docs/design/<service>.md,
l'issue #<n> (critères), et chaque contrat cité dans l'issue.
Diff à relire : git diff origin/dev...HEAD
Applique la grille de docs/workflow/revue.md, sections 1, 2, 3, 6 (et 7 pour le front).
Rends le rapport « Agent Revue » de docs/workflow/agents.md : chaque constat avec fichier:ligne,
règle et source, gravité (BLOQUANT, MAJEUR, MINEUR), correction attendue.
```

## Règle commune à tous les prompts de développement

Chaque prompt « Dev » sous-entend ces lignes ; elles sont aussi dans `AGENTS.md`, que l'agent lit :

```text
- Tu ne modifies ni les tests existants, ni contracts/, ni .github/, scripts/, config-repo/.
- Chaque classe qui expose ou consomme un échange cite son contrat en Javadoc.
- Noms et packages : ceux de docs/design/<service>.md.
- Petits commits Conventional Commits (scope du service), sujet en minuscules, 72 caractères au plus.
- Avant de rendre : make qa-fast vert. Rapport « Agent Dev » de docs/workflow/agents.md, complet.
- Arrête-toi et demande si un contrat ou un test te semble faux, ou si tu dépasses 400 lignes.
```
