# Fiche de tâche

Toute tâche commence par une fiche, ouverte comme issue GitHub avec le modèle « Tâche »
(`.github/ISSUE_TEMPLATE/tache.md`). La fiche est le seul énoncé que l'agent reçoit : ce qui n'y est
pas n'existe pas pour lui.

## Règles de rédaction

- **Un résultat observable par critère**, au format Étant donné / Quand / Alors. Pas de « gérer »,
  « optimiser » ou « robuste » sans critère mesurable.
- **Les contrats par chemin exact**, jamais « le contrat d'appointment ».
- **Les noms de la fiche de conception** (`docs/design/<service>.md`) : classes, ports, handlers.
- **Le hors périmètre est écrit.** C'est lui qui empêche l'agent de déborder.
- **Une fiche tient dans une PR** : moins de 400 lignes (300 en N3). Sinon, on la découpe.

## Modèle

```markdown
## <ID> — <titre à l'impératif>

**Service :** <service>        **Niveau :** <N1|N2|N3>        **Responsable :** @<login>
**Dépend de :** <ID déjà fusionnés, ou « aucune »>
**Branche :** <type>/<scope>-<id>-<description>

### Objectif
<Une ou deux phrases : ce que l'utilisateur ou le système peut faire une fois la tâche finie.>

### Contrats
| Échange | Contrat |
| --- | --- |
| <POST /api/appointments> | contracts/openapi/appointment-service.yaml#/paths/~1api~1appointments/post |
| <corps de requête> | contracts/http/appointment/book-appointment-request.schema.json |
| <événement émis> | contracts/events/appointment-event.schema.json (type APPOINTMENT_CREATED) |
| <codes d'erreur> | contracts/errors/appointment-errors.json : APPT_SLOT_TAKEN, APPT_SLOT_IN_PAST |

### Conception
- Fiche : docs/design/<service>.md, sections <…>
- Classes à créer ou compléter : <BookAppointmentHandler, BookingRuleChain…>
- Patterns imposés : <Chain of Responsibility pour les règles…>
- ADR : <ADR-08, ADR-13…> (extraits à coller dans le brief)

### Critères d'acceptation
1. Étant donné <contexte>, quand <action>, alors <résultat observable : statut, corps, événement, ligne en base>.
2. …
3. Cas d'erreur : étant donné <…>, quand <…>, alors 409 avec le code APPT_SLOT_TAKEN.

### Sécurité et données (N2, N3)
- Rôles autorisés : <PATIENT…> ; tout autre rôle → 403.
- Données de santé : <aucune ; ou : le motif est chiffré et n'apparaît ni dans l'événement ni dans les logs>.

### Périmètre
- Dossiers autorisés : <appointment-service/src/main/java/.../application/command/booking/, …>
- Migrations Flyway : <oui : V<n>__<description>.sql / non>
- Dépendances nouvelles : <aucune / groupe:artefact, accord d'Oumar>

### Hors périmètre
- <ce que l'agent ne doit pas faire, même s'il en voit l'occasion>

### Verrou (rempli à l'étape 3)
- SHA : <…>        Tests : <chemins>
```

## Exemple rempli (extrait)

```markdown
## AP-03 — Réserver un créneau

**Service :** appointment-service   **Niveau :** N3   **Responsable :** @omarbahtoure
**Dépend de :** ST-01, AP-01, AP-02
**Branche :** feat/appointment-ap03-reservation

### Critères d'acceptation
1. Étant donné un médecin vérifié et un créneau libre de sa projection, quand un PATIENT envoie
   POST /api/appointments avec un Idempotency-Key, alors 201 (statut PENDING), le corps valide
   appointment-detail.schema.json, et un événement APPOINTMENT_CREATED est écrit dans l'outbox
   dans la même transaction.
2. Étant donné deux patients qui réservent le même créneau en même temps, quand les deux requêtes
   arrivent, alors une seule réussit et l'autre reçoit 409 APPT_SLOT_TAKEN.
3. Étant donné la même Idempotency-Key rejouée, alors la même réponse est rendue et aucun second
   rendez-vous n'est créé.
4. L'événement ne contient pas le motif de consultation.
```
