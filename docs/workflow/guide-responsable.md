# Guide du responsable (Oumar)

Vous développez les modules critiques et vous êtes la dernière barrière avant `dev`, et le seul à livrer dans `main`.

## Votre boucle quotidienne

| Moment | Action |
| --- | --- |
| Début de journée | Lire les PR ouvertes et l'état de `dev`. `dev` rouge : tout le reste attend. |
| Verrouiller | Relire et verrouiller les tests des fiches N3, y compris DO-06 d'Aubed. Répondre aux questions de niveau ou de contrat. |
| Développer | Une tâche critique à la fois, selon le [cycle](cycle-de-dev.md), avec vos propres agents. |
| Relire | Les PR prêtes, avec la [grille](revue.md). Les PR d'Aubed passent avant vos propres tâches : elles débloquent du travail. |
| Intégrer | Fusionner dans l'ordre du backlog, vérifier `dev` après chaque fusion, mettre à jour `backlog.md`. |

## Vos tâches de développement

Les colonnes O de [backlog.md](backlog.md), dans cet ordre : ST-05, ST-01, ST-03, ST-02, ST-04,
puis auth, gateway, appointment, assistant, bout en bout. Elles sont presque toutes N3 :

- vous écrivez ou reprenez vous-même les tests de l'Agent Tests, ligne à ligne, avant le verrou ;
- tests d'intégration obligatoires, y compris rejeu, doublon, concurrence et accès refusé ;
- PR de moins de 300 lignes ;
- vous demandez à Aubed un second regard, même si c'est vous qui fusionnez.

## Revue d'une PR : l'ordre

1. **CI verte**, y compris « Niveau de rigueur et verrou ». Sinon, rien d'autre à lire.
2. **Description** : niveau, verrou, issue, rapports des deux agents. Il manque quelque chose : renvoyer.
3. **Fiche contre résultat** : la PR fait-elle ce que demandait la fiche, et seulement cela ?
4. **Tests** (`src/test/`, vous êtes CODEOWNER) : chaque critère est-il vraiment prouvé ?
5. **Code de production**, en entier, avec la [grille](revue.md) ; le volet sécurité en N3.
6. **N3** : lancer la branche en local et dérouler le cas nominal à la main.
7. Décider : « Approve » ou « Request changes » avec des constats sourcés.

## Fusionner

1. La branche est à jour avec `dev` (sinon, demandez la mise à jour au pilote, ou faites-la).
2. CI verte en push et en PR.
3. Case « bypass » (elle ne couvre que la revue), puis **Squash and merge**.
4. Le titre du squash fait 66 caractères au plus : GitHub ajoute « (#NN) » et commitlint limite à 72.
5. `make up` si un service a changé ; mise à jour de `backlog.md` ; issue fermée.

## Livrer dans `main`

Quand le parcours prévu marche sur `dev` (en fin de journée pendant le rendu) :

1. PR `dev → main`, titre `chore(ci): livrer v0.<n>` ; la CI tourne (sans limite de taille ni verrou).
2. Fusion avec **Create a merge commit** (seule méthode autorisée sur `main`).
3. `git switch main && git pull && git tag -a v0.<n> -m "<ce qui marche>" && git push origin v0.<n>`.

`main` ne reçoit jamais de correctif direct : on corrige dans `dev`, puis on livre.

## Ce que vous seul décidez

- Le niveau de chaque fiche, et toute dérogation (taille, dépendance nouvelle, constat MAJEUR accepté).
- Tout changement de contrat, d'ADR, de CI, de configuration ou de secret.
- L'annulation d'une PR qui casse `dev`, et chaque livraison `dev → main`.

## Signaux d'alerte

| Signal | Réaction |
| --- | --- |
| Un rapport d'agent dit « aucun écart » mais le diff sort du périmètre | Refuser la PR, resserrer la fiche. |
| Des tests qui testent l'implémentation au lieu du comportement | Refuser le verrou, faire réécrire. |
| Une PR qui grossit au fil des corrections | Découper : une fiche par sujet. |
| Une même erreur d'agent qui revient | Ajouter la règle dans `AGENTS.md` (PR `docs(docs)`). |
| Un contrat contourné « pour aller vite » | Bloquant, sans exception. |
