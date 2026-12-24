# Décisions d'architecture

Le texte complet de chaque décision est dans le document « Architecture technique détaillée », section 1. Une décision ne change que par une PR qui modifie ce fichier et le document.

| N° | Décision |
| --- | --- |
| ADR-01 | Microservices et chorégraphie événementielle |
| ADR-02 | Cinq services métier |
| ADR-03 | Hexagonal ou en couches selon le service |
| ADR-04 | Une base par service |
| ADR-05 | Kafka via Spring Kafka, domaine derrière un port |
| ADR-06 | Un topic par entité |
| ADR-07 | Enveloppe d'événement versionnée |
| ADR-08 | Transactional Outbox |
| ADR-09 | Consommateurs idempotents et DLQ |
| ADR-10 | REST synchrone seulement si indispensable |
| ADR-11 | HTTP Service Clients au lieu d'OpenFeign |
| ADR-12 | Eureka et Spring Cloud Gateway |
| ADR-13 | Timeouts, retry, circuit breaker, Idempotency-Key |
| ADR-14 | CQRS niveau 1 et projections |
| ADR-15 | Repository : port ou Spring Data |
| ADR-16 | Records et MapStruct, pas de bibliothèque métier partagée |
| ADR-17 | platform-starter |
| ADR-18 | Cache L1 Caffeine et L2 Valkey |
| ADR-19 | JWT RS256 et rotation des clés |
| ADR-20 | MFA TOTP pour DOCTOR et ADMIN |
| ADR-21 | OpenBao pour secrets et chiffrement |
| ADR-22 | Annotations pour la plomberie, décorateurs pour le métier |
| ADR-23 | IA : API en V1, Ollama en V2, anonymisation |
| ADR-24 | Infrastructure gratuite |
| ADR-25 | Config Server |
| ADR-26 | Logs structurés, Loki, Alloy |
| ADR-27 | Dernières versions stables |
| ADR-28 | Projection locale des horaires |

## Écarts du rendu

Les décisions ci-dessus ne changent pas. Ce tableau dit où le code de `dev` s'en écarte pour le rendu.
Les coupes sont listées dans [plan-rendu.md](../workflow/plan-rendu.md).

| ADR | Prévu | Réel dans le code |
| --- | --- | --- |
| ADR-28 | Projection locale des horaires, alimentée par `doctor-schedules` | `DoctorAvailabilityAdapter` appelle doctor-service en REST à chaque réservation. Le topic existe, mais rien n'y publie ni ne le lit. |
| ADR-20 | MFA TOTP pour DOCTOR et ADMIN | `tabib.security.mfa-required: false` en profil `dev`, le profil de tous les services dans Compose, y compris avec `docker-compose.prod.yml`. `@RequireMfa` est posé, mais l'enrôlement et la vérification TOTP ne sont pas dans `dev`. |
| ADR-21 | OpenBao pour les secrets et le chiffrement | OpenBao est coupé (profil Compose `secrets`). Les secrets viennent de `.env`. Motifs et téléphones sont chiffrés en AES-GCM par l'application ; la clé privée de signature est en clair dans `auth_db`. |
| ADR-10, ADR-11 | REST rare, par HTTP Service Clients | Deux appels d'appointment-service vers doctor-service (créneaux, nom affiché), écrits avec `RestClient`, à une adresse fixe sans Eureka. |
| ADR-13 | Timeouts, retry, circuit breaker, `Idempotency-Key` | Timeouts et `Idempotency-Key` présents. Ni retry ni circuit breaker sur ces appels. |
| ADR-14 | Projections de lecture | Statistiques et recherche lisent directement les tables d'écriture. |
| ADR-16 | MapStruct | Dépendance déclarée, aucun `@Mapper` : les conversions sont écrites à la main. |
| ADR-18 | Cache Caffeine et Valkey | Valkey démarre, mais aucun service ne l'utilise. |
| ADR-19 | Rotation des clés de signature | RS256, JWKS et rotation des refresh tokens présents. Rien ne lance la rotation des clés. |
| ADR-23 | Assistant par API de LLM | assistant-service est un squelette. Orientation par LLM non fusionnée : à vérifier. |
| ADR-25 | Config Server sur Git et OpenBao | Profil `native` : fichiers de `config-repo/` lus directement. |
| ADR-26 | Loki et Alloy | Logs structurés configurés. Le profil Compose `observability` existe : à vérifier. |
