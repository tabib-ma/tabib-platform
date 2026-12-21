# api-gateway, discovery-server, config-server

Peu de code : surtout de la configuration (`config-repo/`). Les classes ci-dessous sont les seules à écrire.

## api-gateway (Spring Cloud Gateway, WebFlux)

```
com.teleconsult.gateway
├── filter      CorrelationIdFilter, SecurityHeadersFilter, StripSensitiveHeadersFilter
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
  class CorrelationIdFilter
  class StripSensitiveHeadersFilter
  class SecurityHeadersFilter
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

  CorrelationIdFilter ..|> GlobalFilter
  StripSensitiveHeadersFilter ..|> GlobalFilter
  SecurityHeadersFilter ..|> GlobalFilter
  GatewaySecurityConfig --> JwksCache
  GatewaySecurityConfig --> MfaRouteRule
  UserOrIpKeyResolver ..|> KeyResolver
```

| Pattern | Classe | Pourquoi |
| --- | --- | --- |
| Chain of Responsibility | `GlobalFilter` ordonnés comme au §4.2 du document : corrélation → en-têtes de sécurité → JWT → rate limit → nettoyage → route → timeout et disjoncteur | Un aspect par filtre ; l'ordre est explicite (`@Order`) |
| Strategy | `KeyResolver` : `UserOrIpKeyResolver` | Clé de quota = utilisateur s'il est connecté, sinon IP |
| Proxy | La passerelle elle-même | Point d'entrée unique ; les services ne sont pas exposés (ADR-12) |
| Cache | `JwksCache` | Clés publiques en mémoire, rechargées si un `kid` est inconnu (rotation, ADR-19) |

Règles : la passerelle ne contient **aucune** logique métier et ne lit aucun corps de requête.
`StripSensitiveHeadersFilter` retire les en-têtes internes envoyés par le client.
`GatewayErrorHandler` renvoie les codes `COMMON_*` de `contracts/errors/common-errors.json`.

## discovery-server

Une seule classe : `DiscoveryApplication` avec `@EnableEurekaServer`. Rien d'autre.

## config-server

`ConfigApplication` (`@EnableConfigServer`) et `ConfigServerSecurity` (santé publique, le reste en authentification basique).
Backend composite : Git (`config-repo/`) puis OpenBao (secrets). Aucune autre classe.
