package com.enterprise.keycloak.federation.registry;

import org.keycloak.models.RealmModel;
import org.keycloak.provider.Provider;

import java.util.List;
import java.util.Optional;

/**
 * Provider interface for dynamic IdP registry management
 * Allows runtime registration/deregistration of IdPs without Keycloak restart
 */
public interface DynamicIdPRegistry extends Provider {
    
    /**
     * Register a new IdP configuration
     * 
     * @param realm The realm to register the IdP in
     * @param request The IdP configuration request
     * @return The created IdP configuration
     * @throws ValidationException if the configuration is invalid
     */
    IdPConfig registerIdP(RealmModel realm, IdPConfigRequest request) throws ValidationException;
    
    /**
     * Update an existing IdP configuration
     * 
     * @param realm The realm containing the IdP
     * @param idpId The IdP identifier
     * @param request The updated IdP configuration
     * @return The updated IdP configuration
     * @throws ValidationException if the configuration is invalid
     */
    IdPConfig updateIdP(RealmModel realm, String idpId, IdPConfigRequest request) throws ValidationException;
    
    /**
     * Delete an IdP configuration
     * Cascades to routing rules that reference this IdP
     * 
     * @param realm The realm containing the IdP
     * @param idpId The IdP identifier
     * @return true if the IdP was deleted, false if not found
     */
    boolean deleteIdP(RealmModel realm, String idpId);
    
    /**
     * Get an IdP configuration by ID
     * 
     * @param realm The realm containing the IdP
     * @param idpId The IdP identifier
     * @return The IdP configuration if found
     */
    Optional<IdPConfig> getIdP(RealmModel realm, String idpId);
    
    /**
     * List all IdP configurations for a realm
     * 
     * @param realm The realm to list IdPs for
     * @return List of IdP configurations
     */
    List<IdPConfig> listIdPs(RealmModel realm);
    
    /**
     * List enabled IdP configurations for a realm
     * 
     * @param realm The realm to list IdPs for
     * @return List of enabled IdP configurations
     */
    List<IdPConfig> listEnabledIdPs(RealmModel realm);
    
    /**
     * Test IdP connectivity
     * 
     * @param realm The realm containing the IdP
     * @param idpId The IdP identifier
     * @return Test result with connectivity status
     */
    IdPTestResult testIdP(RealmModel realm, String idpId);
}
