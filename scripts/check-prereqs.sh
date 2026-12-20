#!/usr/bin/env bash
# Vérifie les outils nécessaires sur le poste. Usage : make prereqs
set -uo pipefail
fail=0
ok()   { printf "  \033[32mOK\033[0m   %-16s %s\n" "$1" "$2"; }
ko()   { printf "  \033[31mNON\033[0m  %-16s %s\n" "$1" "$2"; fail=1; }
warn() { printf "  \033[33m--\033[0m   %-16s %s\n" "$1" "$2"; }

# major_of "<texte>" -> premier nombre trouvé
major_of() { grep -oE '[0-9]+' <<<"$1" | head -1; }

check() { # nom commande version_min indice_installation [optionnel]
  local name=$1 cmd=$2 min=$3 hint=$4 optional=${5:-}
  if ! command -v "${cmd%% *}" >/dev/null 2>&1; then
    [ -n "$optional" ] && warn "$name" "absent (facultatif) : $hint" || ko "$name" "absent : $hint"
    return
  fi
  local v; v=$($cmd 2>&1 | grep -v "JAVA_TOOL_OPTIONS" | grep -m1 -iE "version|^v?[0-9]")
  local m; m=$(major_of "$v")
  if [ -n "$min" ] && [ -n "$m" ] && [ "$m" -lt "$min" ]; then ko "$name" "$v (minimum $min) : $hint"; else ok "$name" "$v"; fi
}

echo "Prérequis du poste"
check "git"        "git --version"            2  "https://git-scm.com"
check "java (JDK)" "java -version"            25 "Temurin 25 : https://adoptium.net"
check "node"       "node --version"           22 "https://nodejs.org (LTS 22)"
check "npm"        "npm --version"            10 "fourni avec Node"
check "docker"     "docker --version"         24 "Docker Desktop ou Docker Engine"
check "compose"    "docker compose version"   2  "plugin Docker Compose v2"
check "gitleaks"   "gitleaks version"         8  "https://github.com/gitleaks/gitleaks/releases"
check "make"       "make --version"           3  "paquet make (Windows : via Git Bash, WSL ou Chocolatey)"
check "gh"         "gh --version"             2  "https://cli.github.com (requis pour le responsable des fusions)" optional

if docker info >/dev/null 2>&1; then ok "docker daemon" "démarré"; else ko "docker daemon" "non démarré : lancez Docker"; fi

if [ -d .git ] && [ -f .git/hooks/pre-commit ] && grep -q lefthook .git/hooks/pre-commit 2>/dev/null; then
  ok "hooks lefthook" "installés"
else
  warn "hooks lefthook" "pas encore installés : make setup"
fi

echo
[ $fail -eq 0 ] && echo "Poste prêt." || { echo "Installez les outils marqués NON, puis relancez make prereqs."; exit 1; }
