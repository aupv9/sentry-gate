package com.enterprise.keycloak.federation.liquibase;

import org.keycloak.provider.Provider;
import org.keycloak.provider.ProviderFactory;
import org.keycloak.provider.Spi;

/**
 * SPI for Federation Hub Liquibase migrations.
 */
public class FederationLiquibaseSpi implements Spi {
    
    @Override
    public boolean isInternal() {
        return true;
    }
    
    @Override
    public String getName() {
        return "federation-liquibase";
    }
    
    @Override
    public Class<? extends Provider> getProviderClass() {
        return Provider.class;
    }
    
    @Override
    public Class<? extends ProviderFactory> getProviderFactoryClass() {
        return FederationLiquibaseProviderFactory.class;
    }
}
