# Cycle de développement d'une tâche

Dix étapes, toujours dans cet ordre. Chaque étape a un responsable, une sortie et une porte :
on ne passe pas à l'étape suivante tant que la porte n'est pas franchie.

```
0 Fiche → 1 Branche → 2 Tests (Agent Tests) → 3 Verrou → 4 Code (Agent Dev) → 5 Contrôles locaux
→ 6 Revue agent → 7 PR → 8 Revue humaine → 9 Intégration et fusion
```

Pour un N1, les étapes 2 et 3 sont fusionnées dans l'étape 4 (l'Agent Dev écrit tests et code),
et l'étape 6 est facultative.

---

## 0. Fiche

| | |
| --- | --- |
| **Qui** | Le responsable du module (voir `backlog.md`) ; Oumar fixe le niveau. |
| **Quoi** | Ouvrir une issue avec le modèle « Tâche » (`fiche-tache.md`) et la remplir entièrement. |
| **Sortie** | Issue `#N` : identifiant (`AP-03`…), niveau, contrats cités par chemin, fiche de conception, ADR, critères d'acceptation, hors périmètre. |
| **Porte** | Aucun champ vide. Pour N3 : Oumar a relu la fiche. Les dépendances de la fiche sont fusionnées. |

## 1. Branche

| | |
| --- | --- |
| **Qui** | Le pilote (l'humain qui pilote les agents sur cette tâche). |
| **Quoi** | `git switch dev && git pull && git switch -c <type>/<scope>-<id>-<description>` |
| **Exemple** | `feat/appointment-ap03-reservation` |
| **Porte** | `make branch` vert. Une branche vit trois jours au plus. |

## 2. Tests d'acceptation (N2, N3)

| | |
| --- | --- |
| **Qui** | Agent Tests, piloté par le responsable du module. |
| **Quoi** | Brief « Agent Tests » de `agents.md`. L'agent écrit **uniquement** des fichiers de test : un test par critère d'acceptation, les cas d'erreur du catalogue, les tests de conformité aux contrats. |
| **Sortie** | Des tests qui échouent pour la bonne raison : la fonctionnalité n'existe pas encore (classe absente ou comportement manquant). Les noms de classes viennent de la fiche de conception. |
| **Porte** | Chaque critère d'acceptation de la fiche est couvert par au moins un test, nommé dans le rapport de l'agent. |

## 3. Relecture et verrou des tests (N2, N3)

| | |
| --- | --- |
| **Qui** | N2 : le pilote. N3 : Oumar, ligne à ligne. |
| **Quoi** | Vérifier que les tests disent exactement ce que disent la fiche et les contrats, ni plus ni moins. Corriger, puis valider : `git commit -m "test(<scope>): verrouiller les tests de <ID>"` |
| **Sortie** | Le **SHA du verrou** (`git rev-parse --short HEAD`), noté dans l'issue. |
| **Porte** | Aucun test ne vérifie un détail d'implémentation non demandé. Aucune donnée réelle dans les jeux de test. |

Le verrou reste local jusqu'à l'étape 7 : le hook de pré-push lance les tests, qui sont encore
rouges. Oumar relit de toute façon tout `src/test/` dans la PR (CODEOWNERS) ; s'il refuse un test,
le responsable le corrige dans un **nouveau** verrou et l'Agent Dev reprend à l'étape 4.

## 4. Implémentation

| | |
| --- | --- |
| **Qui** | Agent Dev, dans une session neuve. |
| **Quoi** | Brief « Agent Dev » de `agents.md`, avec le SHA du verrou. L'agent code jusqu'à ce que les tests verrouillés passent, en petits commits Conventional Commits. |
| **Interdit** | Modifier un test existant ou un contrat, sortir du périmètre de la fiche, ajouter une dépendance sans accord. |
| **Sortie** | Code + rapport de livraison (format fixé dans `agents.md`). |
| **Porte** | L'agent déclare `make qa-fast` vert et liste chaque critère d'acceptation avec le test qui le prouve. |

## 5. Contrôles locaux

| | |
| --- | --- |
| **Qui** | Le pilote, lui-même (jamais seulement sur la parole de l'agent). |
| **Quoi** | `make qa-fast` ; `make locked-tests LOCK=<sha>` (N2, N3) ; `make it` sur le module touché (N2, N3). |
| **Porte** | Tout est vert. Le diff ne touche que les fichiers annoncés dans la fiche. |

## 6. Revue par l'Agent Revue (N2, N3)

| | |
| --- | --- |
| **Qui** | Agent Revue, dans une session qui n'a **jamais** vu l'implémentation. |
| **Quoi** | Brief « Agent Revue » de `agents.md` : fiche + contrats + diff (`git diff origin/dev...HEAD`). Il applique la grille de `revue.md` et rend une liste de constats classés. |
| **Ensuite** | Chaque constat bloquant est corrigé par l'Agent Dev (retour à l'étape 4, nouveaux commits) ou réfuté par écrit par le pilote. |
| **Porte** | Zéro constat bloquant ouvert. |

## 7. Pull request

| | |
| --- | --- |
| **Qui** | Le pilote. |
| **Quoi** | `git push -u origin <branche>`, puis PR vers `dev` avec le modèle rempli. |
| **Contenu obligatoire** | `Niveau : N?`, `Verrou : <sha>` (N2, N3), `Refs #<issue>`, le rapport de l'Agent Dev, le rapport de l'Agent Revue et ses suites. |
| **Porte** | CI verte, y compris le contrôle du verrou. |

## 8. Revue humaine

| | |
| --- | --- |
| **Qui** | Oumar pour toutes les PR ; Aubed en second regard sur les PR d'Oumar. |
| **Quoi** | Grille de `revue.md`. N3 : Oumar lance la branche en local. |
| **Sortie** | « Approve » ou « Request changes » avec des constats précis. Un changement demandé repasse par l'étape 4, puis 5 et 6. |
| **Porte** | Toutes les conversations résolues. |

## 9. Intégration et fusion

| | |
| --- | --- |
| **Qui** | Oumar, seul. |
| **Quoi** | Mettre la branche à jour avec `dev` si elle est en retard, attendre la CI verte, **Squash and merge**. Vérifier ensuite que `dev` démarre (`make up`) si un service a changé. Fermer l'issue, cocher la tâche dans `backlog.md`. |
| **Porte** | `dev` vert et démarrable. La livraison vers `main` suit `integration-infra.md` §2. |

---

## Définition de « fini »

Une tâche est finie quand **toutes** ces conditions sont vraies :

- [ ] Chaque critère d'acceptation de la fiche est prouvé par un test nommé.
- [ ] Chaque DTO, endpoint, événement ou code d'erreur touché cite son contrat et a un test de conformité.
- [ ] Les tests verrouillés n'ont pas changé (CI) et passent.
- [ ] Les migrations Flyway sont présentes si le schéma change.
- [ ] Aucune donnée de santé dans les logs, événements, cache, emails ou listes.
- [ ] La fiche de conception et, si besoin, l'ADR sont à jour.
- [ ] La PR est fusionnée en squash dans `dev`, `dev` est vert et démarre.

## Quand quelque chose bloque

| Blocage | Réponse |
| --- | --- |
| Un test verrouillé paraît faux | L'Agent Dev s'arrête et l'écrit dans son rapport. Le responsable du test fait un nouveau verrou. |
| Un contrat manque d'un champ | Arrêt. PR `feat(contracts)` séparée (relue par les deux), fusionnée d'abord, puis reprise. |
| L'agent tourne en rond (3 essais sans progrès) | Le pilote resserre la fiche ou découpe la tâche ; il ne laisse pas l'agent élargir le périmètre. |
| La PR dépasse la taille du niveau | Découper la fiche en deux tâches, chacune avec ses tests. |
