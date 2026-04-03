package com.enterprise.keycloak.federation.audit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerConfig;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.clients.producer.RecordMetadata;
import org.apache.kafka.common.serialization.StringSerializer;
import org.keycloak.models.KeycloakSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.Properties;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/**
 * Kafka-based audit streamer implementation
 * 
 * Features:
 * - Async sending to Kafka topics
 * - JSON serialization
 * - At-least-once delivery with retry
 * - Local file backup when Kafka unavailable
 * - Configurable topic names
 */
public class KafkaAuditStreamerProvider extends BufferedAuditStreamerProvider {
    
    private static final Logger logger = LoggerFactory.getLogger(KafkaAuditStreamerProvider.class);
    
    private final KafkaProducer<String, String> producer;
    private final ObjectMapper objectMapper;
    private final String topicName;
    private final boolean enableBackup;
    private final Path backupDirectory;
    
    public KafkaAuditStreamerProvider(KeycloakSession session, Properties kafkaConfig, 
                                       String topicName, boolean enableBackup, 
                                       String backupPath) {
        super();
        
        this.topicName = topicName;
        this.enableBackup = enableBackup;
        this.backupDirectory = enableBackup ? Paths.get(backupPath) : null;
        
        // Initialize Kafka producer
        this.producer = new KafkaProducer<>(kafkaConfig);
        
        // Initialize JSON mapper
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.objectMapper.disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
        
        // Create backup directory if needed
        if (enableBackup && backupDirectory != null) {
            try {
                Files.createDirectories(backupDirectory);
            } catch (IOException e) {
                logger.error("Failed to create backup directory: {}", backupDirectory, e);
            }
        }
        
        logger.info("Kafka audit streamer initialized with topic: {}", topicName);
    }
    
    @Override
    protected void sendEvent(FederationEvent event) throws Exception {
        // Serialize event to JSON
        String json = objectMapper.writeValueAsString(event);
        
        // Create Kafka record with event ID as key for partitioning
        ProducerRecord<String, String> record = new ProducerRecord<>(
                topicName,
                event.getEventId(),
                json
        );
        
        // Add headers for filtering
        record.headers().add("eventType", event.getEventType().name().getBytes());
        if (event.getRealm() != null) {
            record.headers().add("realm", event.getRealm().getBytes());
        }
        if (event.getIdpId() != null) {
            record.headers().add("idpId", event.getIdpId().getBytes());
        }
        
        // Send asynchronously with callback
        Future<RecordMetadata> future = producer.send(record, (metadata, exception) -> {
            if (exception != null) {
                logger.error("Failed to send event to Kafka: {}", event.getEventType(), exception);
            } else {
                logger.debug("Event sent to Kafka: topic={}, partition={}, offset={}", 
                        metadata.topic(), metadata.partition(), metadata.offset());
            }
        });
        
        // Wait for send to complete (with timeout for at-least-once delivery)
        try {
            future.get(5, TimeUnit.SECONDS);
        } catch (Exception e) {
            logger.error("Timeout or error waiting for Kafka send", e);
            throw e;
        }
    }
    
    @Override
    protected void saveToBackup(FederationEvent event) throws Exception {
        if (!enableBackup || backupDirectory == null) {
            return;
        }
        
        try {
            // Create backup file with timestamp
            String filename = String.format("audit-backup-%s.jsonl", 
                    Instant.now().toString().replace(":", "-"));
            Path backupFile = backupDirectory.resolve(filename);
            
            // Serialize event
            String json = objectMapper.writeValueAsString(event);
            
            // Append to backup file
            try (FileWriter writer = new FileWriter(backupFile.toFile(), true)) {
                writer.write(json);
                writer.write("\n");
            }
            
            logger.info("Event saved to backup: {}", backupFile);
        } catch (IOException e) {
            logger.error("Failed to save event to backup", e);
            throw e;
        }
    }
    
    @Override
    public void close() {
        logger.info("Closing Kafka audit streamer");
        
        // Flush and close parent
        super.close();
        
        // Close Kafka producer
        if (producer != null) {
            try {
                producer.flush();
                producer.close(java.time.Duration.ofSeconds(10));
            } catch (Exception e) {
                logger.error("Error closing Kafka producer", e);
            }
        }
    }
    
    /**
     * Create default Kafka configuration
     */
    public static Properties createDefaultKafkaConfig(String bootstrapServers) {
        Properties props = new Properties();
        
        // Basic configuration
        props.put(ProducerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        props.put(ProducerConfig.KEY_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        props.put(ProducerConfig.VALUE_SERIALIZER_CLASS_CONFIG, StringSerializer.class.getName());
        
        // Performance and reliability
        props.put(ProducerConfig.ACKS_CONFIG, "1"); // Leader acknowledgment
        props.put(ProducerConfig.RETRIES_CONFIG, 3);
        props.put(ProducerConfig.RETRY_BACKOFF_MS_CONFIG, 100);
        props.put(ProducerConfig.MAX_IN_FLIGHT_REQUESTS_PER_CONNECTION, 5);
        props.put(ProducerConfig.ENABLE_IDEMPOTENCE_CONFIG, true);
        
        // Batching for performance
        props.put(ProducerConfig.BATCH_SIZE_CONFIG, 16384);
        props.put(ProducerConfig.LINGER_MS_CONFIG, 10);
        props.put(ProducerConfig.COMPRESSION_TYPE_CONFIG, "snappy");
        
        // Buffer configuration
        props.put(ProducerConfig.BUFFER_MEMORY_CONFIG, 33554432); // 32MB
        
        // Timeout configuration
        props.put(ProducerConfig.REQUEST_TIMEOUT_MS_CONFIG, 30000);
        props.put(ProducerConfig.DELIVERY_TIMEOUT_MS_CONFIG, 120000);
        
        return props;
    }
}
