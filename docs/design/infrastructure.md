# api-gateway, discovery-server, config-server

Peu de code : surtout de la configuration (`config-repo/`). Les classes ci-dessous sont les seules à écrire.

## api-gateway (Spring Cloud Gateway, WebFlux)

```
com.teleconsult.gateway
├── filter      CorrelationIdGlobalFilter, SecurityHeadersGlobalFilter, StripInternalHeadersFilter
├── security    GatewaySecurityConfig, JwksCache, MfaRouteRule
├── ratelimit   UserOrIpKeyResolver
└── error       GatewayErrorHandler
```

```mermaid
classDiagram
  class GlobalFilter {
    <<interface>>
    +filter(ServerWebExchange exchange, GatewayFilterChain chain) Mono~Void~
  }
  class CorrelationIdGlobalFilter
  class StripInternalHeadersFilter
  class SecurityHeadersGlobalFilter
  class GatewaySecurityConfig {
    +securityWebFilterChain(ServerHttpSecurity http) SecurityWebFilterChain
  }
  class JwksCache {
    +keyFor(String kid) Mono~RSAPublicKey~
    +refresh() Mono~Void~
  }
  class MfaRouteRule {
    +requiresMfa(ServerHttpRequest request) boolean
  }
  class KeyResolver {
    <<interface>>
    +resolve(ServerWebExchange exchange) Mono~String~
  }
  class UserOrIpKeyResolver
  class GatewayErrorHandler {
    +handle(ServerWebExchange exchange, Throwable error) Mono~Void~
  }

  CorrelationIdGlobalFilter ..|> GlobalFilter
  StripInternalHeadersFilter ..|> GlobalFilter
  SecurityHeadersGlobalFilter ..|> GlobalFilter
  GatewaySecurityConfig --> JwksCache
  GatewaySecurityConfig --> MfaRouteRule
  UserOrIpKeyResolver ..|> KeyResolver
```

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Chain of Responsibility | `GlobalFilter` ordonnés (corrélation → nettoyage → sécurité → rate limit → route) | Un aspect par filtre ; l'ordre est explicite (`@Order`) |
| Strategy | `KeyResolver` : `UserOrIpKeyResolver` | Clé de quota = utilisateur s'il est connecté, sinon IP |
| Proxy | La passerelle elle-même | Point d'entrée unique ; les services ne sont pas exposés (ADR-12) |
| Cache | `JwksCache` | Clés publiques en mémoire, rechargées si un `kid` est inconnu (rotation, ADR-19) |

Règles : la passerelle ne contient **aucune** logique métier et ne lit aucun corps de requête.
`StripInternalHeadersFilter` retire tout en-tête `X-Internal-*` venu de l'extérieur.
`GatewayErrorHandler` renvoie les codes `COMMON_*` de `contracts/errors/common-errors.json`.

## discovery-server

Une seule classe : `DiscoveryApplication` avec `@EnableEurekaServer`. Rien d'autre.

## config-server

`ConfigApplication` (`@EnableConfigServer`) et `ConfigServerSecurity` (santé publique, le reste en authentification basique).
Backend composite : Git (`config-repo/`) puis OpenBao (secrets). Aucune autre classe.
