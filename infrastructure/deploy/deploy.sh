#!/usr/bin/env bash
# Déploie une révision sur la VM. Rejouable. Usage, depuis le clone du dépôt, en root :
#   bash infrastructure/deploy/deploy.sh <sha complet du commit>
# En cas d'échec, revient à la dernière version déployée avec succès et sort en erreur.
# Ne supprime jamais un volume. N'affiche jamais une valeur de .env.
# Variables facultatives : STATE_DIR, HEALTH_TIMEOUT et SITE_TIMEOUT (secondes).
set -euo pipefail

export HOME="${HOME:-/root}" # absent sous « az vm run-command »
ROOT="$(git rev-parse --show-toplevel)"
ENV_FILE="$ROOT/.env"
STATE_DIR="${STATE_DIR:-/var/lib/tabib-deploy}"
HEALTH_TIMEOUT="${HEALTH_TIMEOUT:-600}"
SITE_TIMEOUT="${SITE_TIMEOUT:-300}"
REQUIRED=(PUBLIC_HOST TABIB_REGISTRY POSTGRES_PASSWORD CONFIG_PASSWORD VALKEY_PASSWORD
  TABIB_SECURITY_PHONEKEY TABIB_APPOINTMENT_REASONKEY TABIB_DOCTORSERVICE_BASEURL)

info() { printf '%s\n' "$*"; }
die() { printf 'ERREUR : %s\n' "$*" >&2; exit 1; }

# Lit une variable de .env sans exécuter le fichier.
env_value() { sed -n "s/^$1=//p" "$ENV_FILE" | tail -n 1 | tr -d '\r'; }

compose() {
  docker compose --env-file "$ENV_FILE" -f "$ROOT/infrastructure/docker-compose.yml" \
    -f "$ROOT/infrastructure/docker-compose.prod.yml" --profile core "$@"
}

check_env() {
  [ -f "$ENV_FILE" ] || die ".env absent : le créer sur la VM (docs/deploiement.md)."
  chmod 600 "$ENV_FILE"
  local name missing=""
  # Un SMTP à moitié rempli perdrait les emails sans bruit : tout ou rien.
  if [ -n "$(env_value SMTP_HOST)" ]; then
    REQUIRED+=(SMTP_PORT SMTP_USERNAME SMTP_PASSWORD SMTP_FROM)
  else
    info "SMTP_HOST vide : les emails restent dans Mailpit."
  fi
  for name in "${REQUIRED[@]}"; do
    [ -n "$(env_value "$name")" ] || missing+=" $name"
  done
  [ -z "$missing" ] || die "variables absentes ou vides dans .env :$missing"
  [ -n "$(env_value TABIB_AI_API_KEY)" ] || info "TABIB_AI_API_KEY vide : assistant indisponible."
}

# Place le dépôt sur la révision : Compose, config-repo et Caddyfile vont avec les images.
checkout() {
  git -C "$ROOT" cat-file -e "$1^{commit}" 2>/dev/null ||
    git -C "$ROOT" fetch --quiet origin "$1" || return 1
  git -C "$ROOT" checkout --quiet --detach "$1"
}

# Services qui ne sont pas « healthy » (kafka-init se termine : compose up l'a déjà attendu).
not_healthy() {
  local service id state
  for service in $(compose config --services); do
    [ "$service" != kafka-init ] || continue
    id="$(compose ps -q "$service")"
    state=absent
    [ -z "$id" ] || state="$(docker inspect --format \
      '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$id")"
    [ "$state" = healthy ] || printf '%s(%s) ' "$service" "$state"
  done
}

wait_healthy() {
  local waiting end=$((SECONDS + HEALTH_TIMEOUT))
  while waiting="$(not_healthy)"; [ -n "$waiting" ]; do
    [ "$SECONDS" -lt "$end" ] || { info "Pas sains : $waiting"; return 1; }
    sleep 5
  done
  info "Tous les services sont sains."
}

# Page d'accueil puis API publique, à travers Caddy et avec un certificat valide. --resolve :
# une VM ne joint pas toujours sa propre adresse publique.
check_site() {
  local host path end=$((SECONDS + SITE_TIMEOUT))
  host="$(env_value PUBLIC_HOST)"
  for path in / /api/specialties; do
    until curl -fs -o /dev/null --max-time 10 --resolve "$host:443:127.0.0.1" "https://$host$path"; do
      [ "$SECONDS" -lt "$end" ] || { info "Le site ne répond pas : $path"; return 1; }
      sleep 5
    done
  done
  info "Le site répond en HTTPS."
}

# Chaque étape est chaînée : « set -e » ne joue pas dans une fonction testée par « if ».
deploy() {
  export TABIB_TAG="${1:0:7}"
  info "Déploiement de $TABIB_TAG"
  checkout "$1" &&
    compose config --quiet &&
    compose pull --quiet --policy missing &&
    compose up -d --no-build --quiet-pull &&
    wait_healthy &&
    compose exec -T caddy caddy reload --config /etc/caddy/Caddyfile &&
    check_site
}

main() {
  local target="${1:-}" previous=""
  [[ "$target" =~ ^[0-9a-f]{40}$ ]] || die "usage : deploy.sh <sha complet du commit>"
  mkdir -p "$STATE_DIR"
  exec 9>"$STATE_DIR/lock"
  flock -n 9 || die "un déploiement est déjà en cours."
  check_env
  [ ! -f "$STATE_DIR/current" ] || previous="$(cat "$STATE_DIR/current")"

  if deploy "$target"; then
    printf '%s\n' "$target" >"$STATE_DIR/current"
    info "TABIB_DEPLOY_OK $target" # attendu par cd.yml
    return 0
  fi

  compose ps --all --format 'table {{.Service}}\t{{.Status}}' || true
  info "Journaux : sur la VM, docker compose -p tabib logs <service>"
  if [ -z "$previous" ] || [ "$previous" = "$target" ]; then
    die "échec du déploiement, aucune autre version à remettre."
  fi
  info "Retour à la version précédente."
  deploy "$previous" || die "échec du déploiement ET du retour arrière : intervenir sur la VM."
  die "échec du déploiement ; la version ${previous:0:7} est de nouveau en service."
}

main "$@"
