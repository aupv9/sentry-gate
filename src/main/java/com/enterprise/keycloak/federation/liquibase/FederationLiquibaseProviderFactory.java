package com.enterprise.keycloak.federation.liquibase;

import org.jboss.logging.Logger;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.keycloak.provider.Provider;
import org.keycloak.provider.ProviderFactory;
import org.keycloak.provider.Spi;

/**
 * Factory for FederationLiquibaseProvider that runs migrations at Keycloak startup.
 */
public class FederationLiquibaseProviderFactory implements ProviderFactory<Provider> {
    
    private static final Logger logger = Logger.getLogger(FederationLiquibaseProviderFactory.class);
    private static final String PROVIDER_ID = "federation-liquibase";
    private static volatile boolean migrationRun = false;
    
    @Override
    public Provider create(KeycloakSession session) {
        return new FederationLiquibaseProvider(session);
    }
    
    @Override
    public void init(Config.Scope config) {
        logger.info("Initializing Federation Hub Liquibase provider");
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        logger.info("Running Federation Hub database migrations at startup");
        runMigrations(factory);
    }
    
    private void runMigrations(KeycloakSessionFactory factory) {
        if (!migrationRun) {
            synchronized (FederationLiquibaseProviderFactory.class) {
                if (!migrationRun) {
                    KeycloakSession session = factory.create();
                    try {
                        session.getTransactionManager().begin();
                        FederationLiquibaseProvider provider = new FederationLiquibaseProvider(session);
                        provider.update();
                        session.getTransactionManager().commit();
                        migrationRun = true;
                        logger.info("Federation Hub database migrations completed successfully");
                    } catch (Exception e) {
                        logger.errorf(e, "Failed to run Federation Hub database migrations");
                        if (session.getTransactionManager().isActive()) {
                            session.getTransactionManager().rollback();
                        }
                        throw new RuntimeException("Database migration failed", e);
                    } finally {
                        session.close();
                    }
                }
            }
        }
    }
    
    @Override
    public void close() {
        // Nothing to close
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
