# platform-starter

Bibliothèque technique partagée (ADR-17). **Aucune notion métier** : pas de rendez-vous, pas de médecin.
Chaque service l'ajoute en dépendance ; l'auto-configuration branche les briques.

## Packages

Mêmes packages que le document d'architecture (§3.1) :

```
com.teleconsult.platform
├── events        EventEnvelope, EventMetadata, EventEnvelopeFactory
├── outbox        OutboxEventPublisher, EventMapper, OutboxRecord, OutboxRepository, KafkaOutboxRelay
├── consumer      IdempotentEventHandler, ProcessedEventRepository, DeadLetterRouter
├── idempotency   IdempotencyFilter, IdempotencyKeyRepository
├── correlation   CorrelationIdFilter (HTTP), propagation Kafka et clients REST
├── errors        ErrorCode, PlatformException, DomainException, TechnicalException, GlobalExceptionHandler
├── security      configuration resource server, JwksCache, CurrentUser
├── resilience    configurations Resilience4j par défaut
├── cache         CacheManager L1 Caffeine + L2 Valkey
├── audit         AuditLog (port) + implémentation JPA
└── autoconfigure PlatformAutoConfiguration (propriétés platform.*)
```

## Diagramme de classes

```mermaid
classDiagram
  class EventEnvelope~T~ {
    <<record>>
    +UUID eventId
    +String eventType
    +int eventVersion
    +Instant occurredAt
    +String producer
    +String aggregateId
    +String correlationId
    +String causationId
    +T payload
  }
  class EventEnvelopeFactory {
    +wrap(String type, int version, String aggregateId, T payload) EventEnvelope~T~
  }
  class EventMapper~E~ {
    <<interface>>
    +eventType(E event) String
    +aggregateId(E event) String
    +payload(E event) Object
  }
  class OutboxEventPublisher {
    +publish(EventMapper~E~ mapper, E event)
  }
  class KafkaOutboxRelay {
    +relay()
  }
  class OutboxRecord {
    <<entity>>
    +UUID id
    +String topic
    +String key
    +String json
    +Instant createdAt
    +Instant sentAt
  }
  class IdempotentEventHandler~T~ {
    <<abstract>>
    +handle(EventEnvelope~T~ envelope)
    #doHandle(EventEnvelope~T~ envelope)*
  }
  class ProcessedEventRepository {
    <<interface>>
    +exists(UUID eventId) boolean
    +markProcessed(UUID eventId)
  }
  class DeadLetterRouter {
    +route(ConsumerRecord record, Exception cause)
  }
  class ErrorCode {
    <<interface>>
    +code() String
    +httpStatus() int
  }
  class PlatformException {
    <<abstract>>
    +errorCode() ErrorCode
  }
  class DomainException {
    <<abstract>>
  }
  class TechnicalException {
    <<abstract>>
  }
  class GlobalExceptionHandler {
    +handle(PlatformException e) ProblemDetail
    +handleValidation(MethodArgumentNotValidException e) ProblemDetail
    +handleUnexpected(Exception e) ProblemDetail
  }
  class CorrelationIdFilter
  class IdempotencyFilter
  class IdempotencyKeyRepository {
    <<interface>>
    +find(String key, UUID userId) Optional~IdempotencyKey~
    +start(String key, UUID userId, String requestHash)
    +complete(String key, int status, String body)
  }
  class CurrentUser {
    <<record>>
    +UUID id
    +Set~Role~ roles
    +boolean mfa
  }
  class AuditLog {
    <<interface>>
    +recordRead(String resource, UUID id, UUID actor)
    +recordWrite(String resource, UUID id, UUID actor)
  }

  OutboxEventPublisher --> EventEnvelopeFactory
  OutboxEventPublisher --> EventMapper
  OutboxEventPublisher --> OutboxRecord : INSERT même transaction
  KafkaOutboxRelay --> OutboxRecord : FOR UPDATE SKIP LOCKED
  IdempotentEventHandler --> ProcessedEventRepository
  PlatformException --> ErrorCode
  DomainException --|> PlatformException
  TechnicalException --|> PlatformException
  GlobalExceptionHandler ..> PlatformException
  IdempotencyFilter --> IdempotencyKeyRepository
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Template Method | `IdempotentEventHandler.handle()` | Ignorer un doublon, traiter, marquer : même squelette pour tous les consommateurs ; chaque service écrit seulement `doHandle()` |
| Strategy | `EventMapper<E>` | Chaque service dit comment transformer **ses** événements de domaine en payload JSON du contrat, sans que le starter les connaisse |
| Observer (découplé) | `OutboxEventPublisher` → `KafkaOutboxRelay` → Kafka | Le domaine publie sans connaître Kafka ; l'outbox garantit « écrit en base = publié un jour » (ADR-08) |
| Chain of Responsibility | Filtres servlet : `CorrelationIdFilter` → sécurité → `IdempotencyFilter` | Chaque filtre traite un seul aspect et passe la main |
| Singleton (Spring) | Tous les beans | Géré par le conteneur ; jamais de singleton fait main |

## Règles

- Le starter ne dépend d'aucun service. Un service ne modifie jamais le starter dans sa propre PR.
- `ErrorCode`, `DomainException`, `EventEnvelope` sont du Java pur : le domaine des services peut les utiliser sans enfreindre la règle de pureté.
- `IdempotencyFilter` : même clé et même corps → réponse rejouée ; corps différent → `COMMON_IDEMPOTENCY_KEY_REUSED` (422) ; requête encore en cours → `COMMON_IDEMPOTENCY_IN_PROGRESS` (409). Réponses gardées 24 h.
- `GlobalExceptionHandler` journalise une seule fois : `WARN` pour les 4xx, `ERROR` avec la pile pour les 5xx. Jamais de corps de requête dans un log.
