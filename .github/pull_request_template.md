<!-- Titre de la PR : format Conventional Commits, ex. feat(appointment): ajouter la contrainte unique sur le créneau -->

## Contexte
<!-- Pourquoi ce changement ? Lien vers l'issue : Refs #123 -->

## Changements
<!-- Liste courte de ce qui change. -->

## ADR concernées
<!-- Ex. ADR-08 (outbox), ADR-13 (résilience). Une PR qui s'écarte d'une ADR doit d'abord modifier l'ADR. -->

## Comment tester
<!-- Étapes pour vérifier, commandes, données. -->

## Captures (si interface)

## Checklist
- [ ] Le titre et les commits respectent Conventional Commits avec scope
- [ ] La branche respecte `<type>/<scope>-<description>`
- [ ] Les règles de nommage (CONTRIBUTING.md §4) sont respectées
- [ ] Tests ajoutés ou mis à jour ; tous les contrôles `qa` sont verts
- [ ] Aucun secret, aucune donnée de santé réelle, aucun `.env`
- [ ] Aucune donnée de santé dans les logs, les événements ou le cache
- [ ] Contrats (`contracts/`) mis à jour si l'API ou un événement change — relu par les deux membres
- [ ] Migrations Flyway ajoutées si le schéma change
- [ ] Documentation ou ADR mise à jour si nécessaire
