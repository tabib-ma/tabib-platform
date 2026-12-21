<!-- Titre : Conventional Commits, ex. feat(appointment): ajouter la contrainte unique sur le créneau -->
<!-- Les deux lignes suivantes sont lues par la CI (docs/workflow/niveaux-de-rigueur.md). -->
Niveau : N?
Verrou : <sha du commit test(...) — obligatoire en N2 et N3, supprimer la ligne en N1>

Refs #<numéro de l'issue de la fiche>

## Contexte
<!-- Identifiant de la tâche (ex. AP-03) et ce qu'elle apporte. -->

## Contrats concernés
<!-- Chemins exacts : contracts/http/…, contracts/events/…, contracts/errors/… -->

## ADR concernées
<!-- Ex. ADR-08 (outbox). Une PR qui s'écarte d'une ADR doit d'abord modifier l'ADR. -->

## Rapport de l'Agent Dev
<!-- Coller le rapport au format de docs/workflow/agents.md, sans le raccourcir. -->

## Rapport de l'Agent Revue et suites (N2, N3)
<!-- Chaque constat bloquant : corrigé (commit) ou réfuté (raison). -->

## Comment tester
<!-- Commandes et données. -->

## Captures (si interface)

## Checklist
- [ ] Fiche complète, niveau et verrou indiqués ci-dessus
- [ ] Chaque critère d'acceptation est prouvé par un test nommé dans le rapport
- [ ] Chaque classe d'échange cite son contrat ; tests de conformité présents
- [ ] Aucun test existant ni contrat modifié après le verrou (`make locked-tests LOCK=<sha>`)
- [ ] `make qa-fast` vert en local ; `make it` vert sur le module (N2, N3)
- [ ] Titre, commits et branche conformes à `CONTRIBUTING.md`
- [ ] Aucun secret, aucune donnée de santé réelle, aucun `.env`
- [ ] Aucune donnée de santé dans les logs, les événements, le cache ou les emails
- [ ] Migrations Flyway ajoutées si le schéma change
- [ ] Fiche de conception ou ADR mise à jour si nécessaire
