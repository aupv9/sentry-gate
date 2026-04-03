# Project Setup Guide

## Prerequisites

Before building the project, ensure you have the following installed:

1. **Java Development Kit (JDK) 17 or higher**
   - Download from: https://adoptium.net/ or https://www.oracle.com/java/technologies/downloads/
   - Verify installation: `java -version`

2. **Apache Maven 3.8 or higher**
   - Download from: https://maven.apache.org/download.cgi
   - Verify installation: `mvn -version`

3. **Git** (for version control)
   - Download from: https://git-scm.com/downloads

## Project Structure

The project follows standard Maven conventions:

```
keycloak-federation-hub/
├── src/
│   ├── main/
│   │   ├── java/                          # Java source code
│   │   │   └── com/enterprise/keycloak/federation/
│   │   │       ├── router/                # Federation routing components
│   │   │       ├── registry/              # Dynamic IdP registry
│   │   │       ├── enricher/              # Token enrichment
│   │   │       ├── audit/                 # Audit and event streaming
│   │   │       ├── protocol/              # Protocol adapters
│   │   │       ├── cache/                 # Caching layer
│   │   │       ├── resilience/            # Circuit breaker
│   │   │       ├── model/                 # Data models
│   │   │       ├── rest/                  # REST API
│   │   │       └── util/                  # Utilities
│   │   └── resources/
│   │       ├── db/changelog/              # Liquibase migrations
│   │       ├── config/                    # Configuration files
│   │       ├── META-INF/services/         # SPI registrations
│   │       └── logback.xml                # Logging configuration
│   └── test/
│       ├── java/                          # Test source code
│       └── resources/                     # Test resources
├── pom.xml                                # Maven build configuration
├── README.md                              # Project documentation
└── SETUP.md                               # This file
```

## Building the Project

### Using Maven

1. **Clean and compile:**
   ```bash
   mvn clean compile
   ```

2. **Run tests:**
   ```bash
   mvn test
   ```

3. **Package the JAR:**
   ```bash
   mvn clean package
   ```

4. **Skip tests (faster build):**
   ```bash
   mvn clean package -DskipTests
   ```

### Using Windows Batch Script

```cmd
build.bat
```

## Build Output

After a successful build, you'll find:
- JAR file: `target/keycloak-federation-hub.jar`
- Test reports: `target/surefire-reports/`

## Installing to Keycloak

1. **Copy the JAR to Keycloak:**
   ```bash
   copy target\keycloak-federation-hub.jar %KEYCLOAK_HOME%\providers\
   ```

2. **Build Keycloak with the new provider:**
   ```bash
   %KEYCLOAK_HOME%\bin\kc.bat build
   ```

3. **Start Keycloak:**
   ```bash
   %KEYCLOAK_HOME%\bin\kc.bat start-dev
   ```

## Development Setup

### IDE Configuration

#### IntelliJ IDEA
1. Open the project directory
2. IntelliJ will automatically detect the Maven project
3. Wait for dependency resolution
4. Enable annotation processing for Lombok:
   - Settings → Build, Execution, Deployment → Compiler → Annotation Processors
   - Check "Enable annotation processing"

#### Eclipse
1. Import as Maven project
2. Install Lombok plugin from https://projectlombok.org/setup/eclipse
3. Right-click project → Maven → Update Project

#### VS Code
1. Install Java Extension Pack
2. Install Maven for Java extension
3. Open the project folder

### Running Tests in IDE

Tests can be run directly from your IDE:
- IntelliJ: Right-click on test class → Run
- Eclipse: Right-click on test class → Run As → JUnit Test
- VS Code: Click "Run Test" above test methods

## Database Setup

The project uses Liquibase for database migrations. Migrations are located in:
```
src/main/resources/db/changelog/
```

### Running Migrations

Migrations run automatically when Keycloak starts with the extension installed.

To run migrations manually:
```bash
mvn liquibase:update
```

## Configuration

Default configuration is in:
```
src/main/resources/config/default-config.yaml
```

Configuration can be overridden via:
1. Environment variables
2. System properties
3. Keycloak configuration file

## Logging

### Development Logging
- Standard console output with readable format
- Log level: DEBUG for federation components

### Production Logging
- JSON structured logging
- Log files: `logs/federation-hub.json`
- Daily rotation with 30-day retention

### Changing Log Levels

Edit `src/main/resources/logback.xml`:
```xml
<logger name="com.enterprise.keycloak.federation" level="DEBUG"/>
```

## Troubleshooting

### Build Fails with "Cannot resolve dependencies"

**Solution:** Clear Maven cache and rebuild:
```bash
mvn dependency:purge-local-repository
mvn clean install
```

### Tests Fail

**Solution:** Ensure Java 17+ is being used:
```bash
java -version
mvn -version
```

### Lombok Annotations Not Working

**Solution:** 
1. Ensure Lombok is in your IDE
2. Enable annotation processing
3. Rebuild project

### JAR Not Loading in Keycloak

**Solution:**
1. Check Keycloak logs: `%KEYCLOAK_HOME%\data\log\`
2. Verify JAR is in `providers/` directory
3. Run `kc.bat build` after copying JAR
4. Check for dependency conflicts

## Next Steps

After successful setup:
1. Review the requirements document: `.kiro/specs/keycloak-multi-idp-federation-hub/requirements.md`
2. Review the design document: `.kiro/specs/keycloak-multi-idp-federation-hub/design.md`
3. Follow the implementation tasks: `.kiro/specs/keycloak-multi-idp-federation-hub/tasks.md`

## Support

For issues related to:
- **Build problems:** Check Maven logs and dependency versions
- **Keycloak integration:** Review Keycloak SPI documentation
- **Runtime errors:** Check Keycloak logs and federation hub logs

## Additional Resources

- Keycloak Documentation: https://www.keycloak.org/documentation
- Keycloak SPI Guide: https://www.keycloak.org/docs/latest/server_development/
- Maven Documentation: https://maven.apache.org/guides/
- Liquibase Documentation: https://docs.liquibase.com/
