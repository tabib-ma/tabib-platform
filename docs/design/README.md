# Conception des classes

Une fiche par service. Chaque fiche part des contrats (`contracts/`) et des ADR (`docs/adr/`) :
les noms des DTO reprennent les titres des schémas JSON, les codes d'erreur ceux de `contracts/errors/`.

| Fiche | Style | Patterns principaux |
| --- | --- | --- |
| [platform-starter](platform-starter.md) | Bibliothèque technique | Template Method, Chain of Responsibility, Decorator |
| [gateway, discovery, config](infrastructure.md) | Spring Cloud | Chain of Responsibility, Strategy |
| [auth-service](auth-service.md) | En couches | Strategy, Builder, State, Factory Method, Proxy |
| [doctor-service](doctor-service.md) | En couches + CQRS niveau 1 | Builder, Strategy, Observer (outbox), Adapter |
| [appointment-service](appointment-service.md) | Hexagonal | State, Chain of Responsibility, Command, Strategy, Decorator, Adapter |
| [notification-service](notification-service.md) | Hexagonal léger | Template Method, Strategy, Factory Method, Adapter |
| [assistant-service](assistant-service.md) | Hexagonal léger | Decorator, Chain of Responsibility, Adapter, Strategy |
| [frontend](frontend.md) | React par fonctionnalité | Facade + Proxy (`apiFetch`), Observer (TanStack Query), Provider, Guard, Adapter |

## Règles communes à toutes les fiches

1. **Dépendances vers l'intérieur** : `web → service/application → domain`. Le domaine ne connaît ni Spring, ni JPA, ni Kafka, ni Jackson (ArchUnit).
2. **DTO = records**, un par schéma JSON. Une entité JPA ne sort jamais de la couche persistance.
3. **Mappers MapStruct** à la frontière : `web` (DTO ↔ commande/vue) et `persistence` (entité JPA ↔ domaine).
4. **Événements** : record de domaine → `OutboxEventPublisher` (même transaction) → relais → Kafka. L'`EventEnvelope` du starter enveloppe chaque payload.
5. **Erreurs** : une enum `XxxErrorCode implements ErrorCode` par service, alignée sur son catalogue, et des exceptions qui étendent `DomainException` ou `TechnicalException`. Le `GlobalExceptionHandler` du starter les transforme en ProblemDetail.
6. **Temps** : jamais `Instant.now()` dans le domaine ; un `ClockPort` (hexagonal) ou un `Clock` injecté (couches).
7. **Pas de Mediator**, pas de bus de commandes : un handler par commande, appelé directement par le contrôleur.
8. **Annotations pour la plomberie** (`@Transactional`, `@Retry`, `@Cacheable`), **décorateurs explicites pour le métier** (ADR-22).

Légende des diagrammes : `<<record>>` DTO ou valeur immuable, `<<port>>` interface du domaine,
`<<adapter>>` implémentation d'un port, `-->` dépendance, `..|>` implémente, `--|>` hérite.
