#!/usr/bin/env bash
# Crée les deux règles (rulesets) de protection de main via l'API GitHub.
# Prérequis : gh auth login, droits admin sur le dépôt.
# Les rulesets sont gratuits sur un dépôt public ; sur un dépôt privé il faut GitHub Pro
# (inclus dans le GitHub Student Developer Pack).
# Usage : bash scripts/protect-main.sh <owner>/<repo>
set -euo pipefail
REPO="${1:?usage: protect-main.sh <owner>/<repo>}"

checks='[
  {"context":"conventions"},{"context":"secrets"},{"context":"backend"},
  {"context":"frontend"},{"context":"security"},{"context":"quality"}
]'

# Règle 1 — pour tout le monde, sans exception (le responsable des fusions aussi) :
# PR obligatoire, 1 approbation d'un code owner, conversations résolues, contrôles verts,
# historique linéaire (squash), ni force push ni suppression.
gh api -X POST "repos/$REPO/rulesets" --input - <<JSON
{
  "name": "main - qualite obligatoire",
  "target": "branch",
  "enforcement": "active",
  "conditions": {"ref_name": {"include": ["refs/heads/main"], "exclude": []}},
  "bypass_actors": [],
  "rules": [
    {"type": "deletion"},
    {"type": "non_fast_forward"},
    {"type": "required_linear_history"},
    {"type": "pull_request", "parameters": {
      "required_approving_review_count": 1,
      "dismiss_stale_reviews_on_push": true,
      "require_code_owner_review": true,
      "require_last_push_approval": true,
      "required_review_thread_resolution": true,
      "allowed_merge_methods": ["squash"]
    }},
    {"type": "required_status_checks", "parameters": {
      "strict_required_status_checks_policy": true,
      "required_status_checks": $checks
    }}
  ]
}
JSON

# Règle 2 — seuls les administrateurs (le responsable des fusions) peuvent mettre à jour main,
# et uniquement en fusionnant une PR qui respecte déjà la règle 1.
gh api -X POST "repos/$REPO/rulesets" --input - <<'JSON'
{
  "name": "main - fusion par le responsable",
  "target": "branch",
  "enforcement": "active",
  "conditions": {"ref_name": {"include": ["refs/heads/main"], "exclude": []}},
  "bypass_actors": [{"actor_id": 5, "actor_type": "RepositoryRole", "bypass_mode": "pull_request"}],
  "rules": [{"type": "update"}]
}
JSON

echo "Règles créées. Donnez à votre binôme le rôle Write (pas Admin)."
