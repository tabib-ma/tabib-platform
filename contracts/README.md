# Contrats

Source de vérité des échanges entre services et avec le front. Le code suit les contrats, jamais l'inverse.

| Dossier | Contenu |
| --- | --- |
| `events/` | Schémas JSON des événements Kafka (enveloppe + payload) |
| `http/` | Schémas JSON des corps REST et du ProblemDetail |
| `openapi/`, `asyncapi/` | Description des API et des topics ; leurs corps pointent vers les schémas |
| `errors/` | Codes d'erreur stables par service |
| `examples/valid/<schéma>/` | Exemples qui doivent être acceptés |
| `examples/invalid/<schéma>/` | Contre-exemples qui doivent être refusés (ex. un motif dans un événement) |

`npm run contracts` vérifie tout : schémas, exemples, contre-exemples, références et codes d'erreur.
La CI le lance à chaque push. Les tests Java lisent les mêmes exemples pour vérifier la sérialisation.

Règles :
- Ajouter un champ : même `eventVersion`. Renommer, retirer ou changer un type : `eventVersion + 1`.
- Aucune donnée de santé (motif, symptôme, diagnostic) dans un événement ou une liste.
- Toute modification se fait par PR relue par les deux membres (CODEOWNERS).
