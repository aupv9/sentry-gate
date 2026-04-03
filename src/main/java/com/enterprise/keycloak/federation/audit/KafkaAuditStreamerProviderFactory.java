package com.enterprise.keycloak.federation.audit;

import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Properties;

/**
 * Factory for creating KafkaAuditStreamerProvider instances
 */
public class KafkaAuditStreamerProviderFactory implements AuditStreamerProviderFactory {
    
    private static final Logger logger = LoggerFactory.getLogger(KafkaAuditStreamerProviderFactory.class);
    private static final String PROVIDER_ID = "kafka";
    
    private Properties kafkaConfig;
    private String topicName;
    private boolean enableBackup;
    private String backupPath;
    
    @Override
    public AuditStreamerProvider create(KeycloakSession session) {
        return new KafkaAuditStreamerProvider(session, kafkaConfig, topicName, enableBackup, backupPath);
    }
    
    @Override
    public void init(Config.Scope config) {
        // Read Kafka configuration
        String bootstrapServers = config.get("bootstrapServers", "localhost:9092");
        topicName = config.get("topic", "keycloak-federation-events");
        enableBackup = config.getBoolean("enableBackup", true);
        backupPath = config.get("backupPath", "/tmp/keycloak-audit-backup");
        
        // Create Kafka configuration
        kafkaConfig = KafkaAuditStreamerProvider.createDefaultKafkaConfig(bootstrapServers);
        
        // Allow overriding any Kafka property via config
        config.getPropertyNames().forEach(key -> {
            if (key.startsWith("kafka.")) {
                String kafkaKey = key.substring(6); // Remove "kafka." prefix
                String value = config.get(key);
                kafkaConfig.put(kafkaKey, value);
                logger.debug("Kafka config override: {}={}", kafkaKey, value);
            }
        });
        
        logger.info("Kafka audit streamer factory initialized: bootstrapServers={}, topic={}", 
                bootstrapServers, topicName);
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // No post-initialization needed
    }
    
    @Override
    public void close() {
        // Cleanup handled by provider instances
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
}
