# assistant-service

Oriente un patient vers une spécialité. **Jamais de diagnostic.** Style **hexagonal léger** ; l'IA est un port.
V1 : API externe ; V2 : Ollama (ADR-23). Contrats : `contracts/openapi/assistant-service.yaml`,
`contracts/http/assistant/`, `contracts/errors/assistant-errors.json`.

## Packages

```
com.teleconsult.assistant
├── domain
│   ├── model      OrientationRequest, SpecialtySuggestion, Confidence, OrientationOutcome
│   ├── policy     MedicalSafetyPolicy, EmergencyKeywords
│   ├── exception  AssistantErrorCode, AssistantException
│   └── port       AiAssistantPort, DoctorSearchPort, OrientationLog
├── application
│   └── command    OrientPatientHandler
└── infrastructure
    ├── web        AssistantController, DTO records
    ├── ai         SpringAiAssistantAdapter, AnonymizingAiAssistant, CachingAiAssistant, MeteredAiAssistant,
    │              Anonymizer, PromptTemplates
    ├── doctor     DoctorServiceClient (@HttpExchange), HttpDoctorSearchAdapter
    └── persistence JpaOrientationLog
```

## Diagramme de classes

```mermaid
classDiagram
  class MedicalSafetyPolicy {
    +screen(String question) Optional~EmergencyAlert~
    +sanitize(SpecialtySuggestion suggestion) SpecialtySuggestion
  }
  class OrientationOutcome {
    <<sealed interface>>
  }
  class EmergencyAlert {
    <<record>>
    +String message
    +String emergencyNumber
  }
  class SpecialtySuggestion {
    <<record>>
    +String specialtyCode
    +Confidence confidence
    +String explanation
  }
  class Confidence {
    <<enumeration>>
    LOW
    MEDIUM
    HIGH
  }
  class OrientPatientHandler {
    +handle(UUID patientId, String question) OrientationOutcome
  }
  class AiAssistantPort {
    <<port>>
    +suggestSpecialty(String anonymizedQuestion, List~String~ allowedCodes) SpecialtySuggestion
  }
  class DoctorSearchPort {
    <<port>>
    +verifiedDoctors(String specialtyCode, int limit) List~DoctorCard~
  }
  class OrientationLog {
    <<port>>
    +record(UUID patientId, String specialtyCode, Confidence confidence, boolean emergency)
  }
  class MeteredAiAssistant {
    <<decorator>>
  }
  class AnonymizingAiAssistant {
    <<decorator>>
  }
  class CachingAiAssistant {
    <<decorator>>
  }
  class SpringAiAssistantAdapter {
    <<adapter>>
  }
  class Anonymizer {
    +anonymize(String text) String
  }
  class HttpDoctorSearchAdapter {
    <<adapter>>
  }

  EmergencyAlert ..|> OrientationOutcome
  SpecialtySuggestion ..|> OrientationOutcome
  SpecialtySuggestion --> Confidence
  OrientPatientHandler --> MedicalSafetyPolicy
  OrientPatientHandler --> AiAssistantPort
  OrientPatientHandler --> DoctorSearchPort
  OrientPatientHandler --> OrientationLog
  MeteredAiAssistant ..|> AiAssistantPort
  AnonymizingAiAssistant ..|> AiAssistantPort
  CachingAiAssistant ..|> AiAssistantPort
  SpringAiAssistantAdapter ..|> AiAssistantPort
  MeteredAiAssistant --> AnonymizingAiAssistant
  AnonymizingAiAssistant --> CachingAiAssistant
  CachingAiAssistant --> SpringAiAssistantAdapter
  AnonymizingAiAssistant --> Anonymizer
  HttpDoctorSearchAdapter ..|> DoctorSearchPort
```

## Patterns

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Decorator | Metered → Anonymizing → Caching → SpringAi | Métriques, anonymisation et cache s'empilent sans toucher à l'appel au LLM ; l'ordre garantit que le cache ne voit que du texte anonymisé |
| Adapter | `SpringAiAssistantAdapter` (V1 API, V2 Ollama), `HttpDoctorSearchAdapter` | Passer de l'API à Ollama = changer la configuration, pas le domaine |
| Chain of Responsibility (garde-fous) | `MedicalSafetyPolicy.screen()` avant, `sanitize()` après | L'urgence court-circuite le LLM ; la réponse est filtrée (spécialité connue, aucune formule de diagnostic) |
| Sealed type | `OrientationOutcome` = `EmergencyAlert` ou `SpecialtySuggestion` | Miroir du `oneOf` du contrat |
| Strategy | `PromptTemplates` par fournisseur | Le prompt peut différer entre l'API et le modèle local |

## Règles

- La question n'est jamais stockée ni journalisée ; `OrientationLog` garde seulement le code de spécialité, la confiance et le drapeau d'urgence.
- Le LLM ne peut proposer qu'un code de la liste `allowedCodes` (spécialités actives) ; sinon repli sur la médecine générale avec `LOW`.
- Disjoncteur ouvert ou délai dépassé (30 s) → `ASSIST_UNAVAILABLE` (503) ; le front propose la recherche par spécialité.
