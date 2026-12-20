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
