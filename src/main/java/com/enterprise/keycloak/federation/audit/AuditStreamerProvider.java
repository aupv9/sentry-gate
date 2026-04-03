package com.enterprise.keycloak.federation.audit;

import org.keycloak.provider.Provider;

import java.util.concurrent.CompletableFuture;

/**
 * Provider interface for streaming federation audit events to external systems
 * 
 * Implementations can stream events to various targets like Kafka, Elasticsearch,
 * SIEM systems, or local file storage.
 */
public interface AuditStreamerProvider extends Provider {
    
    /**
     * Stream a federation event synchronously
     * 
     * @param event The federation event to stream
     * @throws AuditStreamingException if streaming fails
     */
    void streamEvent(FederationEvent event) throws AuditStreamingException;
    
    /**
     * Stream a federation event asynchronously
     * 
     * @param event The federation event to stream
     * @return CompletableFuture that completes when event is streamed
     */
    CompletableFuture<Void> streamEventAsync(FederationEvent event);
    
    /**
     * Flush any buffered events immediately
     * 
     * This should be called during shutdown or when immediate delivery is required.
     */
    void flush();
    
    /**
     * Get the current buffer size
     * 
     * @return Number of events currently buffered
     */
    int getBufferSize();
    
    /**
     * Check if the streamer is healthy and able to send events
     * 
     * @return true if streamer is operational
     */
    boolean isHealthy();
    
    /**
     * Get statistics about event streaming
     * 
     * @return Streaming statistics
     */
    AuditStreamingStats getStats();
}
