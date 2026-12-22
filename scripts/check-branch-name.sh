#!/usr/bin/env bash
# Vérifie le nom de branche : <type>/<scope>-<description-kebab-case>  (CONTRIBUTING.md §1)
set -euo pipefail
branch="${1:?usage: check-branch-name.sh <branche>}"

case "$branch" in main|dev|HEAD) exit 0 ;; esac

types='feat|fix|refactor|test|docs|ci|chore|perf'
scopes='gateway|discovery|config|auth|doctor|appointment|notification|assistant|starter|frontend|infra|contracts|docs|ci'
regex="^(${types})/(${scopes})-[a-z0-9]+(-[a-z0-9]+)*$"

if [[ "$branch" =~ $regex ]]; then
  echo "Nom de branche valide : $branch"
else
  echo "Nom de branche invalide : $branch"
  echo "Format attendu : <type>/<scope>-<description-en-kebab-case>"
  echo "Exemple        : feat/appointment-reservation-idempotente"
  exit 1
fi
