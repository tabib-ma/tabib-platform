#!/usr/bin/env bash
# Vérifie qu'aucun test existant ni aucun contrat n'a changé depuis le commit de verrou
# (docs/workflow/cycle-de-dev.md, étape 3). Les nouveaux fichiers de test restent permis.
#
# usage : check-locked-tests.sh <sha-du-verrou> [<tête>] [<base>]
#   <tête> : HEAD par défaut ; <base> : origin/main par défaut.
# Seuls les commits propres à la branche sont examinés : les tests venus de main
# lors d'une mise à jour ne comptent pas.
set -euo pipefail

lock="${1:?usage: check-locked-tests.sh <sha-du-verrou> [<tête>] [<base>]}"
head="${2:-HEAD}"
base="${3:-origin/main}"

git cat-file -e "${lock}^{commit}" 2>/dev/null || { echo "Verrou introuvable : $lock"; exit 1; }
git merge-base --is-ancestor "$lock" "$head" || { echo "Le verrou $lock n'est pas un ancêtre de $head."; exit 1; }

tests='(^|/)src/test/|^frontend/src/.*\.test\.[jt]sx?$'

changes() { git log --no-merges --no-renames --format= --name-only --diff-filter="$1" "$lock..$head" "^$base"; }

bad_tests=$(changes MD | grep -E "$tests" | sort -u || true)
bad_contracts=$(changes AMD | grep -E '^contracts/' | sort -u || true)

if [ -n "$bad_tests$bad_contracts" ]; then
  echo "Fichiers verrouillés modifiés après le verrou $lock :"
  printf '%s\n' $bad_tests $bad_contracts | sed 's/^/  - /'
  echo "Un test ou un contrat ne change jamais pour faire passer l'implémentation."
  echo "S'il est faux : arrêter, le signaler, le faire corriger par le responsable dans un nouveau verrou."
  exit 1
fi
echo "Verrou $lock respecté : aucun test existant ni contrat modifié."
