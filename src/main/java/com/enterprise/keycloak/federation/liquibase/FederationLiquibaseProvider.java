package com.enterprise.keycloak.federation.liquibase;

import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.jboss.logging.Logger;
import org.keycloak.connections.jpa.JpaConnectionProvider;
import org.keycloak.models.KeycloakSession;
import org.keycloak.provider.Provider;

import java.sql.Connection;

/**
 * Provider to run Liquibase migrations for Federation Hub tables.
 */
public class FederationLiquibaseProvider implements Provider {
    
    private static final Logger logger = Logger.getLogger(FederationLiquibaseProvider.class);
    private static final String CHANGELOG_FILE = "db/changelog/db.changelog-master.xml";
    
    private final KeycloakSession session;
    
    public FederationLiquibaseProvider(KeycloakSession session) {
        this.session = session;
    }
    
    public void update() {
        logger.info("Running Federation Hub database migrations");
        
        try {
            JpaConnectionProvider jpaProvider = session.getProvider(JpaConnectionProvider.class);
            Connection connection = jpaProvider.getEntityManager().unwrap(java.sql.Connection.class);
            
            Database database = DatabaseFactory.getInstance()
                .findCorrectDatabaseImplementation(new JdbcConnection(connection));
            
            Liquibase liquibase = new Liquibase(
                CHANGELOG_FILE,
                new ClassLoaderResourceAccessor(getClass().getClassLoader()),
                database
            );
            
            liquibase.update((String) null);
            
            logger.info("Federation Hub database migrations completed successfully");
            
        } catch (Exception e) {
            logger.errorf(e, "Failed to run Federation Hub database migrations");
            throw new RuntimeException("Database migration failed", e);
        }
    }
    
    @Override
    public void close() {
        // Nothing to close
    }
}
