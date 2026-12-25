# Tabib — plateforme de téléconsultation

Monorepo : microservices Spring Boot 4.2, Spring Cloud 2026.0, Kafka, PostgreSQL, React.

En ligne, avec des données fictives : <https://tabib-ma-18207.spaincentral.cloudapp.azure.com>.
Mise en ligne : [docs/deploiement.md](docs/deploiement.md). Soutenance : [docs/soutenance.md](docs/soutenance.md).

| Dossier | Rôle |
| --- | --- |
| `platform-starter/` | Socle technique partagé (ADR-17) |
| `discovery-server/`, `config-server/`, `api-gateway/` | Infrastructure Spring Cloud |
| `auth-service/`, `doctor-service/` | Services en couches |
| `appointment-service/`, `notification-service/`, `assistant-service/` | Services hexagonaux |
| `frontend/` | React + Vite + TypeScript |
| `config-repo/` | Configuration servie par le Config Server |
| `contracts/` | Contrats OpenAPI et AsyncAPI |
| `infrastructure/` | Docker Compose, Kafka, PostgreSQL, observabilité |
| `docs/adr/` | Décisions d'architecture |

## Prérequis

- Git (avec Git Bash sous Windows), Docker Desktop démarré avec Compose v2.
- JDK 25 ou plus récent, Node 22 ou plus récent, gitleaks.
- `make` : facultatif, les commandes équivalentes sont données plus bas.
- Ports libres : 5173, 8025, 8080 et 8761.

`make prereqs` vérifie les outils. Pour contribuer : `make setup` (hooks Git, dépendances du front),
puis `make qa-fast` avant un push.

## Configurer `.env`

```bash
cp .env.example .env
```

| Variable | Valeur |
| --- | --- |
| `POSTGRES_PASSWORD`, `CONFIG_PASSWORD`, `VALKEY_PASSWORD` | `openssl rand -hex 24`, une valeur par variable |
| `TABIB_SECURITY_PHONEKEY`, `TABIB_APPOINTMENT_REASONKEY` | `openssl rand -base64 32`, une valeur par variable |
| `TABIB_DOCTORSERVICE_BASEURL` | `http://<nom>:<port>`, avec le nom et le `SERVER_PORT` de doctor-service dans `infrastructure/docker-compose.yml` |
| `DEMO_ADMIN_PASSWORD`, `DEMO_DOCTOR_PASSWORD`, `DEMO_PATIENT_PASSWORD` | `openssl rand -hex 12` (12 caractères minimum) |
| `TABIB_AI_API_KEY`, `TABIB_AI_BASE_URL`, `TABIB_AI_MODEL` | LLM compatible OpenAI ; vides, l'assistant ne traite que les urgences |
| `OPENBAO_DEV_TOKEN`, `PUBLIC_HOST`, `TABIB_REGISTRY`, `TABIB_TAG`, `SMTP_*` | Inutiles en local |

`.env` n'est jamais commité. PostgreSQL ne lit `POSTGRES_PASSWORD` qu'à la création de son volume :
gardez la même valeur ensuite.

## Démarrer

Avec `make`, dans Git Bash :

```bash
make up          # construit les jars et les images, démarre le profil core
make ps          # attendre que les services soient « healthy »
make demo-data   # données de démo
```

Sans `make`, dans Git Bash :

```bash
./mvnw -B -ntp package -DskipTests
docker compose --env-file .env -f infrastructure/docker-compose.yml --profile core up -d --build
docker compose --env-file .env -f infrastructure/docker-compose.yml ps
bash infrastructure/demo/demo-data.sh
```

Dans PowerShell, remplacez `./mvnw` par `.\mvnw.cmd` ; lancez `demo-data.sh` depuis Git Bash.

| Adresse | Contenu |
| --- | --- |
| <http://localhost:5173> | Front |
| <http://localhost:8080> | API (passerelle) |
| <http://localhost:8025> | Mailpit : emails envoyés par la plateforme |
| <http://localhost:8761> | Eureka : services enregistrés |

## Comptes de démo

Toutes les données sont fictives. Les mots de passe sont ceux de votre `.env`.

| Email | Rôle | Mot de passe |
| --- | --- | --- |
| `admin@tabib.example` | Administrateur | `DEMO_ADMIN_PASSWORD` |
| `cardiologue@tabib.example` | Dr Nadia Alaoui, cardiologie | `DEMO_DOCTOR_PASSWORD` |
| `generaliste@tabib.example` | Dr Karim Idrissi, médecine générale | `DEMO_DOCTOR_PASSWORD` |
| `dermatologue@tabib.example` | Dr Leila Fassi, dermatologie | `DEMO_DOCTOR_PASSWORD` |
| `pediatre@tabib.example` | Dr Hicham Berrada, pédiatrie | `DEMO_DOCTOR_PASSWORD` |
| `patient1@tabib.example` | Patient : rendez-vous confirmé, en attente, annulé | `DEMO_PATIENT_PASSWORD` |
| `patient2@tabib.example` | Patient : rendez-vous confirmé, en attente, refusé | `DEMO_PATIENT_PASSWORD` |

Le script est rejouable. Il garde les comptes, remet la fiche, l'horaire et la validation des
médecins à leur valeur de départ, et recrée un rendez-vous si l'un des statuts prévus manque ou si
le rendez-vous en attente ou confirmé est passé.

> **Admin : démo locale seulement.** Aucune API ne crée d'administrateur. Le script inscrit le compte
> par l'API, puis ajoute le rôle `ADMIN` en SQL dans le conteneur PostgreSQL local (`auth_db`, table
> `user_roles`). N'utilisez jamais cette méthode ailleurs. Tout le reste passe par les API publiques.

## Parcours de démo

### Dans le navigateur

Ouvrez <http://localhost:5173> et connectez-vous avec un compte de démo.

1. `patient1` : **Médecins**, choisir le pédiatre, réserver un créneau.
2. `pediatre` : **Demandes**, accepter le rendez-vous ; il passe dans **Agenda**.
3. `patient1` : **Mes rendez-vous**, voir la confirmation, puis annuler.
4. `admin` : **Indicateurs**, **Comptes** et **Spécialités**.
5. <http://localhost:8025> : lire les emails envoyés à chaque étape.

### Par l'API

Dans un même terminal Git Bash, à la racine.

**1. Préparer le terminal.** `connexion` rend le jeton d'un compte (valable 15 minutes).

```bash
API=http://localhost:8080
secret() { sed -n "s/^$1=//p" .env | tr -d '\r'; }
champ() { grep -o "\"$1\":\"[^\"]*\"" | head -n 1 | cut -d'"' -f4; }
connexion() {
  curl -s "$API/api/auth/login" -H 'Content-Type: application/json' \
    -d "{\"email\":\"$1@tabib.example\",\"password\":\"$(secret "$2")\"}" | champ accessToken
}
```

**2. Le patient cherche un pédiatre et ses créneaux.**

```bash
curl -s "$API/api/doctors?specialty=PEDIATRICS"
PEDIATRE=$(connexion pediatre DEMO_DOCTOR_PASSWORD)
MEDECIN=$(curl -s "$API/api/auth/me" -H "Authorization: Bearer $PEDIATRE" | champ id)
DEBUT=$(date -u -d '+4 days' +%Y-%m-%dT%H:%M:%SZ)
FIN=$(date -u -d '+11 days' +%Y-%m-%dT%H:%M:%SZ)
CRENEAU=$(curl -s "$API/api/doctors/$MEDECIN/slots?from=$DEBUT&to=$FIN" | champ startAt)
echo "$CRENEAU"
```

**3. Le patient réserve.** Le rendez-vous est `PENDING`.

```bash
PATIENT=$(connexion patient1 DEMO_PATIENT_PASSWORD)
CLE=$(openssl rand -hex 16 | sed -E 's/(.{8})(.{4})(.{4})(.{4})/\1-\2-\3-\4-/')
RDV=$(curl -s "$API/api/appointments" -H "Authorization: Bearer $PATIENT" \
  -H 'Content-Type: application/json' -H "Idempotency-Key: $CLE" \
  -d "{\"doctorId\":\"$MEDECIN\",\"startAt\":\"$CRENEAU\"}" | champ id)
echo "$RDV"
```

**4. Le médecin confirme.** Le statut devient `CONFIRMED`.

```bash
curl -s -X PATCH "$API/api/appointments/$RDV/confirm" -H "Authorization: Bearer $PEDIATRE"
```

**5. Le patient relit ses rendez-vous, puis annule** (possible jusqu'à 2 heures avant le début).

```bash
curl -s "$API/api/appointments/me" -H "Authorization: Bearer $PATIENT"
curl -s -X PATCH "$API/api/appointments/$RDV/cancel" -H "Authorization: Bearer $PATIENT" \
  -H 'Content-Type: application/json' -d '{"reason":"Empechement"}'
```

**6. L'administrateur lit les statistiques.** Un patient reçoit une erreur 403 sur la même adresse.

```bash
ADMIN=$(connexion admin DEMO_ADMIN_PASSWORD)
curl -s "$API/api/admin/appointments/stats?from=${DEBUT%T*}&to=${FIN%T*}" -H "Authorization: Bearer $ADMIN"
```

**7. Ouvrir Mailpit**, <http://localhost:8025>, pour lire les emails envoyés.

## Problèmes connus

| Constat | Explication ou solution |
| --- | --- |
| doctor-service ou appointment-service s'arrête avec « checksum mismatch » | Base créée par une ancienne version : recréer `doctor_db` et `appointment_db`, ce qui efface leurs données |
| L'assistant répond « indisponible » | L'une des trois variables `TABIB_AI_*` est vide, ou le LLM ne répond pas |
| Front `unhealthy` alors que la page s'affiche | Image construite avant la correction du `HEALTHCHECK` : relancer `make up` |
| Aucun rendez-vous terminé dans la démo | La téléconsultation ne démarre que de 10 minutes avant à 30 minutes après l'heure prévue |
| D'autres médecins dans la recherche | Fiches de départ des migrations, sans compte de connexion |
| « existe avec un autre mot de passe » | Remettre dans `.env` la valeur du premier lancement de `demo-data` |
| « bloqué après 5 échecs » | Attendre 15 minutes |
| `make contracts`, donc `make qa-fast`, échoue sous Windows | `scripts/check-contracts.mjs` lit mal les chemins avec `\` ; il passe sous Linux |

Règles de contribution : `CONTRIBUTING.md`. Règles pour les agents IA : `AGENTS.md`.

## Crédits

L'habillage du site et le logo s'inspirent de la maquette Figma « Doctor Line (Community) » d'Afsoon
Samivash, Sepideh Omrani, Foroozan Bavandpour, Maryam Mohammadi et Ali Ghofrani, sous licence CC BY 4.0.
