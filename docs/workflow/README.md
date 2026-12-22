# Cadre de développement avec agents IA

Ce dossier fixe **comment** le code de Tabib est écrit, relu, intégré et livré. Les agents IA
écrivent le code ; les humains décident, verrouillent les tests, relisent et fusionnent.
Ces règles sont obligatoires. Celles qui peuvent l'être sont vérifiées par la CI.

## Les cinq principes

1. **Les contrats d'abord.** `contracts/` est la source de vérité. Le code suit les contrats,
   jamais l'inverse. Toute classe qui expose ou consomme un échange cite son contrat.
2. **Les tests avant le code, et verrouillés.** Pour les niveaux N2 et N3, les tests d'acceptation
   sont écrits et relus avant l'implémentation. L'agent qui code n'a pas le droit d'y toucher.
3. **Une tâche = une fiche = une branche = une PR.** Pas de travail sans fiche, pas de PR à plusieurs sujets.
4. **Un agent ne se relit jamais lui-même.** La revue est faite par un autre agent, dans une
   autre session, puis par un humain.
5. **Seul le responsable fusionne.** Rien n'entre dans `dev` sans CI verte et revue humaine ; `main` ne reçoit que des livraisons stables depuis `dev`.

## Ordre de lecture

| Document | Pour qui | Contenu |
| --- | --- | --- |
| [roles.md](roles.md) | Tous | Qui fait quoi : dev, tests, revue, intégration, infra, sécurité, fusion |
| [niveaux-de-rigueur.md](niveaux-de-rigueur.md) | Tous | N1, N2, N3 : ce que chaque niveau exige |
| [cycle-de-dev.md](cycle-de-dev.md) | Tous | Les 10 étapes d'une tâche, de la fiche à la fusion |
| [agents.md](agents.md) | Celui qui pilote un agent | Pack de contexte, briefs à copier, rapport attendu |
| [fiche-tache.md](fiche-tache.md) | Celui qui crée une tâche | Modèle de fiche, à remplir avant tout code |
| [revue.md](revue.md) | Relecteurs | Grille de revue, humaine et agent |
| [integration-infra.md](integration-infra.md) | Tous | Contrats, ordre de fusion, environnements, secrets |
| [backlog.md](backlog.md) | Tous | Toutes les tâches, leur niveau, leur responsable, leurs dépendances |
| [guide-equipier.md](guide-equipier.md) | Aubed | Votre mode d'emploi, étape par étape |
| [guide-responsable.md](guide-responsable.md) | Oumar | Votre boucle quotidienne : verrouiller, relire, intégrer, fusionner |

Ces documents complètent, sans les remplacer : [`AGENTS.md`](../../AGENTS.md) (règles que tout agent
applique), [`CONTRIBUTING.md`](../../CONTRIBUTING.md) (branches, commits, nommage),
[`contracts/README.md`](../../contracts/README.md), [`docs/design/`](../design/README.md) et
[`docs/adr/`](../adr/README.md).

## Vocabulaire

| Terme | Sens |
| --- | --- |
| **Fiche** | Description d'une tâche (modèle `fiche-tache.md`) : périmètre, contrats, critères d'acceptation. |
| **Niveau** | N1, N2 ou N3 : le degré de rigueur exigé, fixé dans la fiche par le responsable. |
| **Pack de contexte** | La liste fermée des fichiers donnés à un agent. Rien d'autre. |
| **Brief** | Le message écrit à l'agent, copié depuis `agents.md` et complété. |
| **Verrou** | Le commit `test(...)` qui fige les tests d'acceptation. Son SHA est noté dans la PR (`Verrou : <sha>`). |
| **Rapport** | Ce que l'agent rend à la fin, au format fixé ; il devient la description de la PR. |
| **Agent Tests, Agent Dev, Agent Revue** | Trois rôles d'agent séparés, jamais tenus par la même session. |
