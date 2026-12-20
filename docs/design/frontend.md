# frontend

React + Vite + TypeScript, organisé **par fonctionnalité** (doc §10). Les types viennent des contrats :
un type TypeScript par schéma JSON de `contracts/http/`.

## Dossiers

```
frontend/src
├── app          App, routes, fournisseurs (QueryClientProvider, SessionProvider)
├── shared
│   ├── api      httpClient, problem (ProblemDetail → message), types générés des contrats
│   ├── auth     SessionProvider, useSession, ProtectedRoute, tokenStore (mémoire)
│   └── ui       composants sans logique métier
└── features     auth, doctors, appointments, teleconsultation, assistant, admin
    └── <feature>  api.ts (requêtes), hooks.ts (React Query), pages/, components/
```

## Diagramme

```mermaid
classDiagram
  class HttpClient {
    +get(url) Promise
    +post(url, body, options) Promise
    -withAuth(request) Request
    -withCorrelationId(request) Request
    -refreshOnce() Promise
  }
  class TokenStore {
    -accessToken String
    +get() String
    +set(token)
    +clear()
  }
  class SessionProvider {
    +login(LoginRequest request)
    +verifyMfa(MfaVerifyRequest request)
    +logout()
  }
  class ProtectedRoute {
    +roles Role[]
    +requireMfa boolean
  }
  class AppointmentsApi {
    +book(BookAppointmentRequest body, idempotencyKey) Promise~AppointmentDetail~
    +mine(status, page) Promise~AppointmentPage~
    +cancel(id, CancelAppointmentRequest body) Promise~AppointmentDetail~
  }
  class useBookAppointment {
    <<hook>>
  }
  class BookingPage {
    <<container>>
  }
  class SlotPicker {
    <<presenter>>
  }

  HttpClient --> TokenStore
  SessionProvider --> HttpClient
  SessionProvider --> TokenStore
  ProtectedRoute --> SessionProvider
  AppointmentsApi --> HttpClient
  useBookAppointment --> AppointmentsApi
  BookingPage --> useBookAppointment
  BookingPage --> SlotPicker
```

## Patterns

| Pattern | Élément | Pourquoi |
| --- | --- | --- |
| Proxy | `HttpClient` | Ajoute jeton, `X-Correlation-Id`, `Idempotency-Key` ; sur 401, un seul refresh puis rejoue la requête |
| Observer | React Query (`useQuery`, invalidation après mutation) | Les écrans se mettent à jour sans état global fait main |
| Container / Presenter | `BookingPage` (données) / `SlotPicker` (affichage) | Les composants d'affichage se testent sans réseau |
| Guard | `ProtectedRoute` | Rôle et MFA vérifiés avant d'afficher une page ; le serveur reste l'autorité |
| Adapter | `problem.ts` | Transforme un ProblemDetail (`code`) en message lisible, une seule table de traduction |

## Règles

- Access token **en mémoire** seulement ; refresh token en cookie HttpOnly (ESLint interdit `localStorage` et `sessionStorage`).
- Aucun `dangerouslySetInnerHTML` ; CSP stricte (nginx) qui n'autorise que `meet.jit.si` en iframe.
- Une `Idempotency-Key` (UUID) par tentative de réservation, réutilisée si l'utilisateur reclique.
