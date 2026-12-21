# Guide de l'équipier (Aubed)

Votre mode d'emploi. Il résume les autres documents ; en cas de doute, ce sont eux qui font foi.

## Votre périmètre

Vous êtes responsable de **doctor-service**, **notification-service**, du **frontend**, de
**discovery** et **config-server**, et du **docker-compose de démo**. La liste exacte de vos tâches
est dans [backlog.md](backlog.md) (colonne A).

Vous ne touchez pas : `contracts/`, `.github/`, `scripts/`, `config-repo/`, `platform-starter/`, les
secrets, ni le code des services d'Oumar. Si vous en avez besoin, demandez-le.

## Installation (une fois)

```bash
git clone https://github.com/tabib-ma/tabib-platform.git && cd tabib-platform
make prereqs     # Java 25, Node 22, Docker, gitleaks…
make setup       # hooks Git (commitlint, lefthook)
make qa-fast     # doit être vert sur main
```

## Pour chaque tâche

1. **Prendre la tâche** suivante de votre colonne dont les dépendances sont fusionnées.
2. **Écrire la fiche** : issue « Tâche », modèle de [fiche-tache.md](fiche-tache.md). Remplissez tout :
   contrats par chemin exact, classes de `docs/design/<service>.md`, critères Étant donné / Quand / Alors,
   hors périmètre. Mettez le niveau du backlog ; demandez à Oumar en cas de doute.
3. **Créer la branche** : `git switch main && git pull && git switch -c feat/doctor-do03-horaires`.
4. **N2 : faire écrire les tests** par un Agent Tests (brief de [agents.md](agents.md)). Relisez-les :
   chaque critère a un test, rien de plus. Corrigez, puis verrouillez :
   `git commit -m "test(doctor): verrouiller les tests de DO-03"` et notez le SHA dans l'issue.
   **N1 :** passez directement à l'étape 5 ; l'Agent Dev écrit tests et code.
5. **Faire coder** par un Agent Dev, **dans une nouvelle session**, avec le brief « Agent Dev » et le SHA du verrou.
6. **Vérifier vous-même** : `make qa-fast`, `make locked-tests LOCK=<sha>` (N2), `make it` (N2).
   Relisez le diff : seuls les dossiers de la fiche doivent avoir changé.
7. **N2 : faire relire** par un Agent Revue, **dans une nouvelle session**. Faites corriger chaque
   constat bloquant par l'Agent Dev, ou expliquez par écrit pourquoi il est faux.
8. **Pousser et ouvrir la PR** vers `main` avec le modèle : `Niveau`, `Verrou`, `Refs #`, rapport de
   l'Agent Dev, rapport de l'Agent Revue et ses suites.
9. **Suivre la revue d'Oumar** : chaque changement demandé repasse par les étapes 5 à 7.
10. **Après la fusion** : mettez à jour vos autres branches avec `git merge origin/main`.

## Ce que vous donnez à l'agent

Exactement le pack de contexte de [agents.md](agents.md) : `AGENTS.md`, la fiche, la fiche de
conception du service, les contrats cités, les catalogues d'erreurs, les extraits d'ADR. Pas le
dépôt entier, pas les autres services.

## Ce que vous exigez de l'agent

- Le rapport complet, au format fixé. Un rapport sans tableau « critère → test » est refusé.
- Aucun test existant modifié, aucun contrat modifié.
- Chaque classe d'échange cite son contrat.
- `make qa-fast` vert — que vous relancez vous-même.

## Ce que vous rendez à Oumar

Une PR qui coche toute la checklist du modèle, de moins de 400 lignes, verte, avec les deux rapports.
Si quelque chose n'a pas été fait, c'est écrit dans « Non fait / reste à faire ».

## Vos points de vigilance

| Tâche | Vigilance |
| --- | --- |
| DO-05, créneaux | Les bornes : fuseau horaire, fin de journée, absences qui chevauchent. Testez-les toutes. |
| DO-06, publication des horaires (N3) | Oumar écrit ou valide les tests ; appointment en dépend. |
| NO-02, NO-03, notifications | Aucun motif de consultation dans un email ; un événement rejoué n'envoie pas deux emails. |
| FE-01, socle front (N2) | Les jetons ne passent que par `AuthProvider` et `tokenStore` ; Oumar relit. |
| FE-08, assistant | L'urgence s'affiche toujours en premier, telle que la renvoie le contrat. |

## Les réflexes

- Dans le doute sur un contrat : on s'arrête et on demande. On ne contourne jamais.
- Une branche vit trois jours au plus ; sinon, la fiche est trop grosse.
- Jamais de `--no-verify`, de force-push, de secret ni de vraie donnée de santé.
