package com.enterprise.keycloak.federation.cache;

import com.enterprise.keycloak.federation.model.entity.FederationIdPConfigEntity;
import com.enterprise.keycloak.federation.model.entity.FederationRoutingRuleEntity;
import com.enterprise.keycloak.federation.model.repository.FederationIdPConfigRepository;
import com.enterprise.keycloak.federation.model.repository.FederationRoutingRuleRepository;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.RealmModel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Duration;
import java.util.List;

/**
 * Cache warming service to pre-populate cache on startup with frequently accessed data.
 */
public class CacheWarmer {
    
    private static final Logger logger = LoggerFactory.getLogger(CacheWarmer.class);
    
    private final CacheProvider cacheProvider;
    private final FederationIdPConfigRepository idpConfigRepository;
    private final FederationRoutingRuleRepository routingRuleRepository;
    
    public CacheWarmer(
            CacheProvider cacheProvider,
            FederationIdPConfigRepository idpConfigRepository,
            FederationRoutingRuleRepository routingRuleRepository) {
        this.cacheProvider = cacheProvider;
        this.idpConfigRepository = idpConfigRepository;
        this.routingRuleRepository = routingRuleRepository;
    }
    
    /**
     * Warm cache with frequently accessed data for all realms
     * 
     * @param session Keycloak session
     */
    public void warmCache(KeycloakSession session) {
        logger.info("Starting cache warming...");
        
        long startTime = System.currentTimeMillis();
        int totalWarmed = 0;
        
        try {
            // Warm cache for each realm
            for (RealmModel realm : session.realms().getRealmsStream().toList()) {
                totalWarmed += warmRealmCache(realm);
            }
            
            long duration = System.currentTimeMillis() - startTime;
            logger.info("Cache warming completed: {} entries warmed in {}ms", totalWarmed, duration);
            
        } catch (Exception e) {
            logger.error("Error during cache warming", e);
        }
    }
    
    /**
     * Warm cache for a specific realm
     * 
     * @param realm Realm model
     * @return Number of entries warmed
     */
    public int warmRealmCache(RealmModel realm) {
        logger.debug("Warming cache for realm: {}", realm.getName());
        
        int warmed = 0;
        
        try {
            // Warm IdP configurations
            warmed += warmIdPConfigs(realm.getId());
            
            // Warm routing rules
            warmed += warmRoutingRules(realm.getId());
            
            logger.debug("Warmed {} cache entries for realm: {}", warmed, realm.getName());
            
        } catch (Exception e) {
            logger.warn("Error warming cache for realm: {}", realm.getName(), e);
        }
        
        return warmed;
    }
    
    /**
     * Warm IdP configuration cache
     */
    private int warmIdPConfigs(String realmId) {
        try {
            List<FederationIdPConfigEntity> configs = idpConfigRepository.findByRealmAndEnabled(realmId, true);
            
            for (FederationIdPConfigEntity config : configs) {
                String key = CacheKeyGenerator.idpMetadata(config.getId());
                cacheProvider.put(key, config, Duration.ofHours(1));
            }
            
            logger.trace("Warmed {} IdP configs for realm: {}", configs.size(), realmId);
            return configs.size();
            
        } catch (Exception e) {
            logger.warn("Error warming IdP configs for realm: {}", realmId, e);
            return 0;
        }
    }
    
    /**
     * Warm routing rules cache
     */
    private int warmRoutingRules(String realmId) {
        try {
            List<FederationRoutingRuleEntity> rules = routingRuleRepository.findByRealmOrderByPriorityDesc(realmId);
            
            if (!rules.isEmpty()) {
                String key = CacheKeyGenerator.routingRules(realmId);
                cacheProvider.put(key, rules, Duration.ofMinutes(30));
                
                logger.trace("Warmed {} routing rules for realm: {}", rules.size(), realmId);
                return 1; // One cache entry for all rules
            }
            
            return 0;
            
        } catch (Exception e) {
            logger.warn("Error warming routing rules for realm: {}", realmId, e);
            return 0;
        }
    }
    
    /**
     * Invalidate cache for a specific realm
     * 
     * @param realmId Realm identifier
     */
    public void invalidateRealmCache(String realmId) {
        logger.debug("Invalidating cache for realm: {}", realmId);
        
        try {
            // Invalidate routing rules
            cacheProvider.invalidatePattern(CacheKeyGenerator.routingRulesPattern(realmId));
            
            logger.debug("Invalidated cache for realm: {}", realmId);
            
        } catch (Exception e) {
            logger.warn("Error invalidating cache for realm: {}", realmId, e);
        }
    }
    
    /**
     * Invalidate cache for a specific IdP
     * 
     * @param idpId IdP identifier
     */
    public void invalidateIdPCache(String idpId) {
        logger.debug("Invalidating cache for IdP: {}", idpId);
        
        try {
            cacheProvider.invalidatePattern(CacheKeyGenerator.idpPattern(idpId));
            
            logger.debug("Invalidated cache for IdP: {}", idpId);
            
        } catch (Exception e) {
            logger.warn("Error invalidating cache for IdP: {}", idpId, e);
        }
    }
}
