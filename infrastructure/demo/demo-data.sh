#!/usr/bin/env bash
# Données de démo, par les API publiques. Usage : make demo-data, ou bash infrastructure/demo/demo-data.sh
# Rejouable : ce qui existe est gardé, ce qui manque est créé.
# Contrats : contracts/openapi/auth-service.yaml, doctor-service.yaml, appointment-service.yaml.
# Variables facultatives : ENV_FILE (défaut : .env à la racine), API_URL (défaut : http://localhost:8080).
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
ENV_FILE="${ENV_FILE:-$ROOT/.env}"
API_URL="${API_URL:-http://localhost:8080}"
ADMIN_EMAIL="admin@tabib.example"
STATUS=""
RESPONSE=""
TOKEN=""
DOCTOR_ID=""

info() { printf '  %s\n' "$*"; }
die() { printf 'ERREUR : %s\n' "$*" >&2; exit 1; }

# Le rôle ADMIN est donné en SQL dans le conteneur local : jamais contre un autre hôte.
[[ "$API_URL" =~ ^http://(localhost|127\.0\.0\.1)(:[0-9]+)?$ ]] ||
  die "API_URL doit viser localhost : ce script est réservé à la démo locale."

# --- Outils ----------------------------------------------------------------
# read_secret NOM : lit un mot de passe de démo dans .env, sans exécuter le fichier.
read_secret() {
  local value
  value="$(sed -n "s/^$1=//p" "$ENV_FILE" | tail -n 1 | tr -d '\r')"
  [ "${#value}" -ge 12 ] || die "$1 absent ou trop court dans $ENV_FILE (12 caractères minimum)."
  [[ "$value" =~ ^[A-Za-z0-9._@%+=:,/!-]+$ ]] ||
    die "$1 : lettres, chiffres et . _ @ % + = : , / ! - seulement (ni espace ni guillemet)."
  printf '%s' "$value"
}

uuid() {
  local h
  h="$(od -An -N16 -tx1 /dev/urandom | tr -d ' \n')"
  printf '%s-%s-4%s-a%s-%s' "${h:0:8}" "${h:8:4}" "${h:13:3}" "${h:17:3}" "${h:20:12}"
}

# Instant UTC dans N jours (GNU date, sinon BSD date).
utc_in_days() {
  local epoch=$(($(date +%s) + $1 * 86400))
  date -u -d "@$epoch" +%Y-%m-%dT%H:%M:%SZ 2>/dev/null || date -u -r "$epoch" +%Y-%m-%dT%H:%M:%SZ
}

# api MÉTHODE CHEMIN [JETON] [CORPS] : remplit STATUS et RESPONSE. Le corps passe par l'entrée
# standard : accents intacts sous Windows, mot de passe absent de la liste des processus.
api() {
  local out args=(-sS -m 20 -X "$1" -w '\n%{http_code}' -H "Idempotency-Key: $(uuid)")
  if [ -n "${3:-}" ]; then args+=(-H "Authorization: Bearer $3"); fi
  if [ -n "${4:-}" ]; then args+=(-H 'Content-Type: application/json' --data-binary @-); fi
  out="$(printf '%s' "${4:-}" | curl "${args[@]}" "$API_URL$2" 2>/dev/null)" || out=$'\n000'
  STATUS="${out##*$'\n'}"
  RESPONSE="${out%$'\n'*}"
}

expect() { # expect STATUT ACTION
  [ "$STATUS" = "$1" ] || die "$2 : HTTP $STATUS (attendu $1). $RESPONSE"
}

# Première valeur texte d'un champ JSON de premier niveau.
json_field() {
  [[ "$2" =~ \"$1\":\"([^\"]+)\" ]] || die "Champ $1 absent de la réponse."
  printf '%s' "${BASH_REMATCH[1]}"
}

# --- Comptes ---------------------------------------------------------------
login() { # login EMAIL MOT_DE_PASSE : remplit TOKEN
  api POST /api/auth/login "" "{\"email\":\"$1\",\"password\":\"$2\"}"
  [ "$STATUS" != 401 ] || die "$1 existe avec un autre mot de passe que celui de $ENV_FILE."
  [ "$STATUS" != 429 ] || die "$1 est bloqué après 5 échecs : attendez 15 minutes."
  expect 200 "Connexion de $1"
  TOKEN="$(json_field accessToken "$RESPONSE")"
}

ensure_account() { # ensure_account EMAIL MOT_DE_PASSE PRÉNOM NOM RÔLE : remplit TOKEN
  api POST /api/auth/register "" \
    "{\"email\":\"$1\",\"password\":\"$2\",\"firstName\":\"$3\",\"lastName\":\"$4\",\"role\":\"$5\"}"
  case "$STATUS" in
    201) info "$1 : compte créé" ;;
    409) info "$1 : compte déjà présent" ;;
    *) die "Inscription de $1 : HTTP $STATUS. $RESPONSE" ;;
  esac
  login "$1" "$2"
}

# Aucune API ne crée d'admin : le rôle est ajouté en base. DÉMO LOCALE SEULEMENT.
grant_admin() {
  local container
  container="$(docker ps -q --filter label=com.docker.compose.project=tabib \
    --filter label=com.docker.compose.service=postgres | head -n 1)"
  [ -n "$container" ] || die "Conteneur postgres du projet tabib introuvable."
  docker exec -i "$container" psql -U postgres -d auth_db -q -v ON_ERROR_STOP=1 \
    -v email="$ADMIN_EMAIL" <<'SQL' || die "Attribution du rôle ADMIN impossible."
insert into user_roles (user_id, role)
select id, 'ADMIN' from users where email = :'email'
on conflict do nothing;
SQL
}

# --- Médecins --------------------------------------------------------------
# ensure_doctor EMAIL PRÉNOM NOM SPÉCIALITÉ LICENCE MODE DURÉE JOURS : remplit TOKEN et DOCTOR_ID
ensure_doctor() {
  local profile day slots="" try
  ensure_account "$1" "$DOCTOR_PASSWORD" "$2" "$3" DOCTOR
  profile="{\"displayName\":\"Dr $2 $3\",\"bio\":\"Profil fictif de démonstration.\","
  profile+="\"licenseNumber\":\"$5\",\"specialtyCodes\":[\"$4\"],\"consultationMode\":\"$6\"}"
  # La fiche naît d'un événement Kafka (USER_REGISTERED) : on attend qu'elle existe.
  for try in $(seq 1 30); do
    api PUT /api/doctors/me "$TOKEN" "$profile"
    [ "$STATUS" = 404 ] || break
    sleep 2
  done
  expect 200 "Fiche de $1 (essai $try)"
  DOCTOR_ID="$(json_field id "$RESPONSE")"
  for day in $8; do
    slots+="{\"dayOfWeek\":\"$day\",\"start\":\"09:00\",\"end\":\"12:00\"},"
    slots+="{\"dayOfWeek\":\"$day\",\"start\":\"14:00\",\"end\":\"17:00\"},"
  done
  api PUT /api/doctors/me/schedule "$TOKEN" \
    "{\"timezone\":\"Africa/Casablanca\",\"slotDurationMinutes\":$7,\"weeklySlots\":[${slots%,}]}"
  expect 200 "Horaires de $1"
  api PATCH "/api/admin/doctors/$DOCTOR_ID/verification" "$ADMIN_TOKEN" '{"status":"VERIFIED"}'
  expect 200 "Validation de $1 par l'admin"
  info "$1 : fiche, horaires et validation ($4)"
}

# --- Rendez-vous -----------------------------------------------------------
# find_appointment DOCTOR_ID STATUT : id du rendez-vous dans RESPONSE. Un PENDING ou un CONFIRMED
# déjà passé ne compte pas : la démo a besoin de rendez-vous à venir.
find_appointment() {
  local item now
  now="$(utc_in_days 0)"
  while IFS= read -r item; do
    [[ "$item" == *"\"doctorId\":\"$1\""* && "$item" == *"\"status\":\"$2\""* ]] || continue
    if [[ "$2" == PENDING || "$2" == CONFIRMED ]]; then
      [[ "$(json_field startAt "$item")" > "$now" ]] || continue
    fi
    json_field id "$item"
    return 0
  done <<<"${RESPONSE//'},{'/$'}\n{'}"
}

book() { # book JETON_PATIENT DOCTOR_ID JOURS : remplit RESPONSE avec le rendez-vous créé
  local start starts
  api GET "/api/doctors/$2/slots?from=$(utc_in_days "$3")&to=$(utc_in_days $(($3 + 7)))"
  expect 200 "Créneaux du médecin $2"
  starts="$(grep -oE '"startAt":"[^"]+"' <<<"$RESPONSE" | cut -d'"' -f4)" || true
  for start in $starts; do
    api POST /api/appointments "$1" \
      "{\"doctorId\":\"$2\",\"startAt\":\"$start\",\"reason\":\"Rendez-vous de démonstration\"}"
    [ "$STATUS" = 409 ] || break # 409 : créneau pris, on essaie le suivant
  done
  [ -n "$starts" ] || die "Aucun créneau pour le médecin $2."
  expect 201 "Réservation chez $2"
}

# ensure_appointment JETON_PATIENT JETON_MÉDECIN DOCTOR_ID STATUT JOURS
ensure_appointment() {
  local id
  api GET "/api/appointments/me?size=100" "$1"
  expect 200 "Liste des rendez-vous"
  id="$(find_appointment "$3" "$4")"
  if [ -n "$id" ]; then info "$4 : déjà présent"; return; fi
  id="$(find_appointment "$3" PENDING)" # reprise d'une exécution interrompue
  if [ -z "$id" ]; then
    book "$1" "$3" "$5"
    id="$(json_field id "$RESPONSE")"
  fi
  case "$4" in
    PENDING) ;;
    CONFIRMED) api PATCH "/api/appointments/$id/confirm" "$2" ;;
    REJECTED) api PATCH "/api/appointments/$id/reject" "$2" '{"reason":"Créneau indisponible"}' ;;
    CANCELLED) api PATCH "/api/appointments/$id/cancel" "$1" '{"reason":"Empêchement"}' ;;
  esac
  [[ "$RESPONSE" == *"\"status\":\"$4\""* ]] || die "Passage à $4 : HTTP $STATUS. $RESPONSE"
  info "$4 : créé"
}

# --- Exécution -------------------------------------------------------------
for tool in curl docker od sed; do
  command -v "$tool" >/dev/null || die "Commande $tool introuvable."
done
[ -f "$ENV_FILE" ] || die "$ENV_FILE absent : cp .env.example .env, puis remplissez les valeurs."
ADMIN_PASSWORD="$(read_secret DEMO_ADMIN_PASSWORD)"
DOCTOR_PASSWORD="$(read_secret DEMO_DOCTOR_PASSWORD)"
PATIENT_PASSWORD="$(read_secret DEMO_PATIENT_PASSWORD)"

echo "Plateforme ($API_URL)"
for _ in $(seq 1 30); do
  api GET /api/specialties
  [ "$STATUS" != 200 ] || break
  sleep 2
done
expect 200 "La plateforme ne répond pas (make up, puis attendre les services)"
info "prête"

echo "Administrateur"
ensure_account "$ADMIN_EMAIL" "$ADMIN_PASSWORD" Admin Demo PATIENT
grant_admin
login "$ADMIN_EMAIL" "$ADMIN_PASSWORD" # nouveau jeton, avec le rôle ADMIN
ADMIN_TOKEN="$TOKEN"
api GET /api/auth/me "$ADMIN_TOKEN"
[[ "$RESPONSE" == *'"ADMIN"'* ]] || die "Le compte $ADMIN_EMAIL n'a pas le rôle ADMIN."
info "$ADMIN_EMAIL : rôle ADMIN actif"

echo "Médecins"
ensure_doctor cardiologue@tabib.example Nadia Alaoui CARDIOLOGY DEMO-0001 BOTH 30 \
  "MONDAY TUESDAY WEDNESDAY THURSDAY FRIDAY"
D1=$DOCTOR_ID T1=$TOKEN
ensure_doctor generaliste@tabib.example Karim Idrissi GENERAL_MEDICINE DEMO-0002 VIDEO 20 \
  "MONDAY TUESDAY WEDNESDAY THURSDAY FRIDAY SATURDAY"
D2=$DOCTOR_ID T2=$TOKEN
ensure_doctor dermatologue@tabib.example Leila Fassi DERMATOLOGY DEMO-0003 IN_PERSON 30 \
  "MONDAY WEDNESDAY FRIDAY"
D3=$DOCTOR_ID T3=$TOKEN
ensure_doctor pediatre@tabib.example Hicham Berrada PEDIATRICS DEMO-0004 VIDEO 30 \
  "TUESDAY THURSDAY SATURDAY"
D4=$DOCTOR_ID T4=$TOKEN

echo "Patients"
ensure_account patient1@tabib.example "$PATIENT_PASSWORD" Sara Demo PATIENT
P1=$TOKEN
ensure_account patient2@tabib.example "$PATIENT_PASSWORD" Yassine Demo PATIENT
P2=$TOKEN

echo "Rendez-vous de patient1"
ensure_appointment "$P1" "$T1" "$D1" CONFIRMED 1
ensure_appointment "$P1" "$T2" "$D2" PENDING 2
ensure_appointment "$P1" "$T3" "$D3" CANCELLED 3
echo "Rendez-vous de patient2"
ensure_appointment "$P2" "$T2" "$D2" CONFIRMED 1
ensure_appointment "$P2" "$T1" "$D1" PENDING 2
ensure_appointment "$P2" "$T4" "$D4" REJECTED 3

echo "Données de démo prêtes. Comptes : README.md ; mots de passe : $ENV_FILE."
