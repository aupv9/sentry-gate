# Keycloak Multi-IdP Federation Hub

Enterprise-grade IAM gateway for intelligent multi-IdP authentication routing.

## Overview

The Multi-IdP Federation Hub is a Keycloak extension that transforms Keycloak into an enterprise-grade IAM gateway capable of intelligently routing authentication requests across multiple heterogeneous Identity Providers (IdPs). The system operates as a middleware layer within Keycloak, leveraging Keycloak's SPI (Service Provider Interface) architecture.

## Features

- **Dynamic IdP Selection**: Automatically route users to appropriate IdP based on context (email domain, client app, headers)
- **Policy-Based Routing**: Flexible routing rules using DSL with support for complex conditions
- **Multi-Protocol Support**: OIDC, SAML 2.0, and LDAP/Active Directory
- **Token Enrichment**: Enrich authentication tokens with additional claims from external APIs
- **Circuit Breaker**: Protect system from cascading failures with per-IdP circuit breakers
- **Comprehensive Audit**: Stream federation events to Kafka, Elasticsearch, or SIEM systems
- **High Performance**: Multi-tier caching with Redis/Infinispan support
- **Zero-Downtime Operations**: Runtime IdP registration/deregistration via REST API

## Architecture

```
Client Applications
        ↓
Keycloak + Federation Hub
        ↓
Federation Router → Dynamic IdP Registry → Protocol Adapters
        ↓
External IdP Ecosystem (Azure AD, Google, SAML Partners, LDAP)
```

## Requirements

- Java 17 or higher
- Keycloak 23.x or higher
- Maven 3.8+ or Gradle 8+
- PostgreSQL/MySQL (for metadata storage)
- Redis or Infinispan (optional, for distributed caching)
- Kafka (optional, for event streaming)

## Project Structure

```
src/main/java/com/enterprise/keycloak/federation/
├── router/          # Federation routing and policy engine
├── registry/        # Dynamic IdP registry and management
├── enricher/        # Token mapper and claim enricher
├── audit/           # Audit streaming and event handling
├── protocol/        # Protocol adapters (OIDC, SAML, LDAP)
├── cache/           # Multi-tier caching layer
├── resilience/      # Circuit breaker and resilience patterns
├── model/           # JPA entities and domain models
├── rest/            # REST API endpoints
└── util/            # Common utilities

src/main/resources/
├── db/changelog/    # Liquibase database migrations
├── config/          # Default configuration files
├── META-INF/        # SPI registration files
└── logback.xml      # Logging configuration
```

## Building

Build the project using Maven:

```bash
mvn clean package
```

This will create a JAR file in the `target/` directory: `keycloak-federation-hub.jar`

## Installation

1. Copy the JAR file to Keycloak's `providers/` directory:
   ```bash
   cp target/keycloak-federation-hub.jar $KEYCLOAK_HOME/providers/
   ```

2. Restart Keycloak or run the build command:
   ```bash
   $KEYCLOAK_HOME/bin/kc.sh build
   ```

3. Start Keycloak:
   ```bash
   $KEYCLOAK_HOME/bin/kc.sh start
   ```

## Configuration

Configuration can be provided via:
- Environment variables
- System properties
- Configuration file (`config/default-config.yaml`)

See `src/main/resources/config/default-config.yaml` for all available options.

## REST API

The federation hub exposes REST endpoints under `/realms/{realm}/federation-hub/`:

- `POST /idps` - Register new IdP
- `GET /idps` - List all IdPs
- `GET /idps/{idpId}` - Get IdP details
- `PUT /idps/{idpId}` - Update IdP
- `DELETE /idps/{idpId}` - Delete IdP
- `POST /idps/{idpId}/test` - Test IdP connectivity
- `POST /rules` - Create routing rule
- `GET /rules` - List routing rules
- `POST /rules/test` - Test rule evaluation
- `GET /metrics` - Get federation metrics

## Development

### Running Tests

```bash
mvn test
```

### Database Migrations

Database migrations are managed by Liquibase. To run migrations manually:

```bash
mvn liquibase:update
```

To rollback:

```bash
mvn liquibase:rollback -Dliquibase.rollbackCount=1
```

## Logging

The extension uses SLF4J with Logback for logging. JSON structured logging is enabled by default for production environments.

Log files are written to `logs/federation-hub.json` with daily rotation.

## Monitoring

Prometheus metrics are exposed at `/realms/{realm}/federation-hub/metrics`:

- Authentication counts by IdP
- Routing decision latency
- Cache hit ratio
- Circuit breaker states
- Enrichment API performance

## License

Copyright © 2025 Enterprise Keycloak Federation Hub

## Support

For issues and questions, please refer to the project documentation.
