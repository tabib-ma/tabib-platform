# platform-starter

Bibliothèque technique partagée (ADR-17). **Aucune notion métier** : pas de rendez-vous, pas de médecin.
Chaque service l'ajoute en dépendance ; l'auto-configuration branche les briques.

## Packages

```
com.teleconsult.platform
├── events        EventEnvelope, EventEnvelopeFactory, OutboxEventPublisher, OutboxRelay, EventMapper
├── consumer      IdempotentEventHandler, ProcessedEventRepository, DeadLetterRouter
├── errors        ErrorCode, PlatformException, DomainException, TechnicalException, GlobalExceptionHandler
├── web           CorrelationIdFilter, IdempotencyKeyFilter, IdempotencyStore
├── security      JwtAuthenticationConverter, CurrentUser, MfaRequired
├── audit         AuditLog, JdbcAuditLog, Audited
├── time          ClockConfiguration
└── autoconfigure PlatformAutoConfiguration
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
  class OutboxRelay {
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
  class IdempotencyKeyFilter
  class IdempotencyStore {
    <<interface>>
    +find(String key) Optional~StoredResponse~
    +save(String key, String bodyHash, StoredResponse response)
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
  OutboxRelay --> OutboxRecord : FOR UPDATE SKIP LOCKED
  IdempotentEventHandler --> ProcessedEventRepository
  PlatformException --> ErrorCode
  DomainException --|> PlatformException
  TechnicalException --|> PlatformException
  GlobalExceptionHandler ..> PlatformException
  IdempotencyKeyFilter --> IdempotencyStore
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Template Method | `IdempotentEventHandler.handle()` | Ignorer un doublon, traiter, marquer : même squelette pour tous les consommateurs ; chaque service écrit seulement `doHandle()` |
| Strategy | `EventMapper<E>` | Chaque service dit comment transformer **ses** événements de domaine en payload JSON du contrat, sans que le starter les connaisse |
| Observer (découplé) | `OutboxEventPublisher` → `OutboxRelay` → Kafka | Le domaine publie sans connaître Kafka ; l'outbox garantit « écrit en base = publié un jour » (ADR-08) |
| Chain of Responsibility | Filtres servlet : `CorrelationIdFilter` → `IdempotencyKeyFilter` → sécurité | Chaque filtre traite un seul aspect et passe la main |
| Singleton (Spring) | Tous les beans | Géré par le conteneur ; jamais de singleton fait main |

## Règles

- Le starter ne dépend d'aucun service. Un service ne modifie jamais le starter dans sa propre PR.
- `ErrorCode`, `DomainException`, `EventEnvelope` sont du Java pur : le domaine des services peut les utiliser sans enfreindre la règle de pureté.
- `GlobalExceptionHandler` journalise une seule fois : `WARN` pour les 4xx, `ERROR` avec la pile pour les 5xx. Jamais de corps de requête dans un log.
