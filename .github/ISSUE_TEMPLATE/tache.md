---
name: Tâche
about: Fiche de tâche pour un agent IA (docs/workflow/fiche-tache.md)
title: "<ID> — <titre à l'impératif>"
labels: tache
---

**Service :** <service>        **Niveau :** <N1|N2|N3>        **Responsable :** @<login>
**Dépend de :** <ID déjà fusionnés, ou « aucune »>
**Branche :** <type>/<scope>-<id>-<description>

### Objectif
<Une ou deux phrases.>

### Contrats
| Échange | Contrat |
| --- | --- |
|  | contracts/… |

### Conception
- Fiche : docs/design/<service>.md, sections <…>
- Classes à créer ou compléter : <…>
- Patterns imposés : <…>
- ADR : <…>

### Critères d'acceptation
1. Étant donné <…>, quand <…>, alors <…>.

### Sécurité et données (N2, N3)
- Rôles autorisés : <…>
- Données de santé : <…>

### Périmètre
- Dossiers autorisés : <…>
- Migrations Flyway : <oui / non>
- Dépendances nouvelles : <aucune>

### Hors périmètre
- <…>

### Verrou (rempli à l'étape 3)
- SHA : <…>        Tests : <…>
