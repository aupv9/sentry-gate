# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A **Keycloak extension** (the "Multi-IdP Federation Hub") packaged as a single deployable JAR that turns Keycloak into an IAM gateway: it intercepts authentication flows and routes users to the appropriate Identity Provider (Azure AD, Google, SAML partners, LDAP/AD, etc.) based on policy rules, then enriches tokens and streams audit events. It is **not a standalone application** — it builds to a provider JAR that is dropped into a Keycloak server's `providers/` directory.

- Java 17, Maven, Keycloak **23.0.7** (pinned — all `org.keycloak:*` deps are `provided` scope).
- Group/artifact: `com.enterprise.keycloak:keycloak-federation-hub`, version `1.0.0-SNAPSHOT`.
- Root Java package: `com.enterprise.keycloak.federation`.

## Build, test, run

Use the Maven wrapper (`./mvnw` / `mvnw.cmd`) — do not assume a system `mvn`.

```bash
./mvnw clean package            # build the provider JAR (runs tests + shade + assembly)
./mvnw clean package -DskipTests   # faster build, skip tests
./mvnw test                     # run all unit tests
./mvnw test -Dtest=TokenMapperTest          # run a single test class
./mvnw test -Dtest=TokenMapperTest#methodName   # run a single test method
```

Build output: `target/keycloak-federation-hub-1.0.0-SNAPSHOT.jar` (a shaded fat-JAR) plus a `distribution` zip/tar.gz from the assembly plugin.

### Deploy / run locally

The full runtime stack is defined in `docker-compose.yml` (PostgreSQL, Redis, Kafka+Zookeeper, Keycloak, Prometheus, Grafana, Jaeger). The Keycloak image (`Dockerfile`) copies `providers/*.jar` into `/opt/keycloak/providers/` and runs `kc.sh build`.

```bash
./mvnw clean package -DskipTests
cp target/keycloak-federation-hub-*.jar providers/   # the JAR baked into the image lives here
docker-compose up -d                                  # or: docker-compose build keycloak && docker-compose up -d
```

Note: `providers/keycloak-federation-hub-1.0.0-SNAPSHOT.jar` (~42MB) is **checked into git** as the deployment artifact — refresh it when shipping a new build.

`TESTING_GUIDE.md` (written in Vietnamese) documents end-to-end manual verification against a running Keycloak: confirming providers load in the admin console, exercising the REST API, and the email-domain / client / header routing scenarios.

## Architecture

Everything is implemented as **Keycloak SPI providers** — non-invasive extensions, never core modifications. The whole feature set hangs off a handful of SPI entry points wired up in `src/main/resources/META-INF/services/`.

### Authentication request flow (the core path)

1. **`router/FederationHubAuthenticator`** (registered as `org.keycloak.authentication.AuthenticatorFactory`, provider id `federation-hub-authenticator`) intercepts the flow. Add it to a Keycloak authentication flow to activate routing.
2. **`router/ContextParser`** builds an `AuthenticationContext` (email, email domain, client id, headers, IP, partner id) from the request.
3. **`router/FederationRouterProvider`** (`DefaultFederationRouterProvider`) evaluates routing rules via **`RuleDslParser`** (parses YAML/JSON rule DSL) and **`RuleEvaluator`**, returning an `IdPSelectionResult` (selected IdP alias + reason + matched rule, or default).
4. The selected IdP alias is stashed in auth-session notes (`federation.selectedIdp`, etc.) and the user is redirected to that IdP. For B2B, `session/SessionIsolationManager` tags the session with the partner.

### Supporting subsystems (one package each under `.../federation/`)

- **`registry/`** — `DynamicIdPRegistry`: runtime IdP CRUD/validation, no restart needed.
- **`protocol/`** — `ProtocolAdapter` abstraction with `oidc/` and `ldap/` implementations. **SAML is registered in the service file but not implemented** (the `opensaml` deps are commented out in `pom.xml` and there is no `protocol/saml/` package). `ResilientProtocolAdapter` wraps adapters with circuit breaking.
- **`enricher/`** — `TokenMapper` (attribute transform via JSONPath) and `ClaimEnricher` (pull extra claims from external APIs, async w/ timeout).
- **`cache/`** — multi-tier caching: `LocalCacheProvider` (Caffeine), `RedisCacheProvider` (Lettuce), `MultiTierCacheProvider`, plus cluster invalidation. The Infinispan provider is referenced in the service file but **no `InfinispanCacheProvider` class exists** — same gap pattern as SAML.
- **`resilience/`** — Resilience4j circuit breakers / retry / time limiter.
- **`audit/`** — `FederationEventListener` (Keycloak `EventListenerProviderFactory`) + pluggable `AuditStreamerProvider` (logging or Kafka).
- **`metrics/`** / **`tracing/`** — Micrometer/Prometheus metrics and OpenTelemetry (Jaeger/Zipkin) tracing.
- **`session/`** — `PartnerClaimsMapper` (a Keycloak `ProtocolMapper`) and B2B session isolation.
- **`model/`** — JPA `entity/` (`federation_idp_config`, `federation_routing_rule`, `federation_enrichment_config`, `federation_audit_event`), `repository/`, and JSON attribute `converter/`.
- **`liquibase/`** — custom Keycloak `Spi`/`ProviderFactory` that runs the project's own Liquibase changelog inside Keycloak.
- **`rest/`** — `FederationHubResource` (Keycloak `RealmResourceProviderFactory`, id `federation-hub`). REST API is served at `/realms/{realm}/federation-hub/` (IdP CRUD, routing rules, rule test, metrics, health).

### Custom SPIs and a key gotcha

Beyond Keycloak's built-in SPIs, this project defines its **own** SPI interfaces (e.g. `FederationRouterProviderFactory`, `CacheProviderFactory`, `ProtocolAdapterFactory`, `AuditStreamerProviderFactory`) with their own `META-INF/services` files. Pick the right factory implementation by editing that service file.

**Gotcha:** custom SPIs are not always auto-discovered at runtime inside Keycloak. `FederationHubAuthenticator` deliberately does `new DefaultFederationRouterProvider(session)` instead of `session.getProvider(FederationRouterProvider.class)` for this reason (see comment in that file), whereas `FederationHubResource` uses `session.getProvider(...)`. When adding code that needs a federation provider, be aware both patterns exist and the direct-instantiation fallback may be necessary in authenticator/flow contexts.

## Conventions

- **Lombok** is used throughout; annotation processing must be enabled in your IDE. It is `provided` scope and configured in the compiler plugin's `annotationProcessorPaths`.
- **Logging** uses JBoss `org.jboss.logging.Logger` in provider code (Keycloak's runtime logger), while `logback.xml` + Logstash JSON encoder configure structured output. Correlation/userId/realmId/clientId/idpId are carried in MDC.
- **Shade plugin** bundles dependencies into the fat-JAR but **excludes** `org.keycloak:*`, `org.slf4j:*`, `ch.qos.logback:*`, `jakarta.persistence:*`, and `org.liquibase:*` (Keycloak provides these). The `ServicesResourceTransformer` merges `META-INF/services` — keep new SPI registrations there.
- **DB migrations**: Liquibase, master at `src/main/resources/db/changelog/db.changelog-master.xml`, changesets in `changes/`. `./mvnw liquibase:update` runs them manually; at runtime the custom Liquibase provider applies them inside Keycloak.
- **Default config**: `src/main/resources/config/default-config.yaml`, overridable via env vars / system properties.

## Specs and docs caveats

- The design/requirements/task specs live in `.kiro/specs/keycloak-multi-idp-federation-hub/` (`design.md`, `requirements.md`, `tasks.md`) — the authoritative description of intended behavior.
- `PROJECT_STRUCTURE.md` describes only the initial scaffolding ("Task 1") and lists far fewer packages than now exist (no `metrics/`, `tracing/`, `session/`, `liquibase/`). Trust the actual `src/` tree and the `.kiro` specs over `PROJECT_STRUCTURE.md`.
- A stray duplicate `META-INF/services/` exists at the **repo root** (referencing a `FederationRouterSpi` class that does not exist in `src/`). The authoritative service files are under `src/main/resources/META-INF/services/`.
