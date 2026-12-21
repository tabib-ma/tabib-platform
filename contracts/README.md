# Contrats

Source de vérité des échanges entre services et avec le front. Le code suit les contrats, jamais l'inverse.

| Dossier | Contenu |
| --- | --- |
| `events/` | Événements Kafka : enveloppe, user-events, doctor-events, doctor-schedules, appointment-events |
| `http/<service>/` | Corps REST de chaque service, ProblemDetail commun |
| `openapi/` | Une API par service (auth, doctor, appointment, assistant) ; les corps pointent vers `http/` |
| `asyncapi/` | Topics, producteurs et consommateurs |
| `notification/` | Variables des emails et correspondance événement → modèle |
| `errors/` | Codes d'erreur stables : `common-errors.json` (passerelle, starter) et un fichier par service |
| `examples/valid/<schéma>/` | Exemples qui doivent être acceptés |
| `examples/invalid/<schéma>/` | Contre-exemples qui doivent être refusés (donnée de santé dans un événement, clé privée exposée…) |

`npm run contracts` vérifie tout : schémas, exemples, contre-exemples, références et unicité des codes d'erreur.
La CI le lance à chaque push ; le pre-commit aussi, dès qu'un fichier de `contracts/` change.

## En-têtes HTTP communs

| En-tête | Sens | Règle |
| --- | --- | --- |
| `Authorization: Bearer <jwt>` | Requête → service | Claims dans `http/auth/jwt-claims.schema.json` |
| `X-Correlation-Id` | Les deux sens | Créé par la passerelle s'il manque ; repris dans les logs, les ProblemDetail et les événements |
| `Idempotency-Key` | Requête | Obligatoire sur `POST /api/auth/register` et `POST /api/appointments` |
| `Retry-After` | Réponse 429 / 503 | Secondes avant de réessayer |

## Règles

- Ajouter un champ : même `eventVersion`. Renommer, retirer ou changer un type : `eventVersion + 1`.
- Aucune donnée de santé (motif, symptôme, question à l'assistant, diagnostic) dans un événement, une liste, un email ou un log.
- Toute modification se fait par PR relue par les deux membres (CODEOWNERS).
