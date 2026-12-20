# frontend

React + Vite + TypeScript (`strict`), organisé **par fonctionnalité** comme au §10 du document d'architecture.
Le client API et ses types sont **générés par orval** depuis `contracts/openapi/` : un type TypeScript par schéma JSON.

## Dossiers

```
frontend/src/
├── app/            router, providers, layouts par rôle, ProtectedRoute
├── features/
│   ├── auth/           login, MFA (setup, verify), AuthProvider, tokenStore
│   ├── doctors/        recherche, fiche, créneaux
│   ├── appointments/   réservation, historique, détail, salle Jitsi
│   ├── doctor-space/   profil, horaires, demandes à traiter
│   ├── assistant/      orientation IA
│   └── admin/          comptes, vérification médecins, spécialités, statistiques
│       └── chaque feature : api/ · hooks/ · components/ · mappers.ts · types.ts
└── shared/
    ├── api/        apiClient.ts (apiFetch), types générés, ApiError
    ├── ui/         design system (compound components)
    └── lib/
```

`doctor-space` et `admin` sont chargés à la demande : un patient ne télécharge jamais leur code.

## Diagramme

```mermaid
classDiagram
  class apiFetch {
    <<facade>>
    +request(path, options) Promise
    -withAuth(request) Request
    -withCorrelationId(request) Request
    -withIdempotencyKey(request) Request
    -refreshOnce() Promise
  }
  class ApiError {
    +string code
    +number status
    +string correlationId
  }
  class tokenStore {
    -string accessToken
    +get() string
    +set(token)
    +clear()
  }
  class AuthProvider {
    <<provider>>
    +login(LoginRequest request)
    +verifyMfa(MfaVerifyRequest request)
    +logout()
  }
  class ProtectedRoute {
    <<guard>>
    +roles Role[]
    +requireMfa boolean
  }
  class appointmentsApi {
    <<orval>>
    +bookAppointment(BookAppointmentRequest body) Promise~AppointmentDetail~
    +getMyAppointments(params) Promise~AppointmentPage~
    +cancelAppointment(id, CancelAppointmentRequest body) Promise~AppointmentDetail~
  }
  class useBookAppointment {
    <<hook>>
  }
  class mappers {
    <<adapter>>
    +toSlotView(AppointmentView view) SlotView
  }
  class BookingPage {
    <<container>>
  }
  class SlotPicker {
    <<presenter>>
  }

  apiFetch --> tokenStore
  apiFetch ..> ApiError : ProblemDetail
  AuthProvider --> apiFetch
  AuthProvider --> tokenStore
  ProtectedRoute --> AuthProvider
  appointmentsApi --> apiFetch
  useBookAppointment --> appointmentsApi
  useBookAppointment --> mappers
  BookingPage --> useBookAppointment
  BookingPage --> SlotPicker
```

## Patterns

Les patterns du §10.6 du document, avec leur élément :

| Pattern | Élément | Pourquoi |
| --- | --- | --- |
| Facade + Proxy | `apiFetch` | Un seul point d'appel : jeton, `X-Correlation-Id`, `Idempotency-Key` ; sur 401, un seul refresh à la fois puis rejoue ; ProblemDetail → `ApiError` lu par son `code` |
| Custom hooks + Observer | `useBookAppointment`, `useDoctorSearch`, `useMfaSetup` sur TanStack Query | Les écrans se mettent à jour par invalidation après chaque mutation |
| Composants de présentation | `SlotPicker` (props en entrée, aucun appel API) | Se testent sans réseau |
| Provider | `AuthProvider`, `QueryClientProvider` | Session (identifiant, rôles, `mfa`) et cache serveur partagés |
| Route guard | `<ProtectedRoute roles={['DOCTOR']} requireMfa>` | Rôle et MFA vérifiés avant d'afficher ; le back revalide tout |
| Adapter | `mappers.ts` | DTO généré → modèle d'affichage |
| Error Boundary + Suspense | une par écran | Une erreur reste confinée à son écran |
| Strategy | layout et menu choisis selon le rôle | Pas de `if (role)` dispersés |

## Règles

- Access token **en mémoire** (`tokenStore`) ; refresh token en cookie HttpOnly. ESLint interdit `localStorage` et `sessionStorage`.
- Aucun `dangerouslySetInnerHTML` ; CSP stricte qui n'autorise que `meet.jit.si` en iframe.
- Une `Idempotency-Key` (`crypto.randomUUID()`) par tentative de réservation, réutilisée si l'utilisateur reclique.
- Les messages d'erreur viennent d'une seule table `code → message`, alignée sur `contracts/errors/`.
