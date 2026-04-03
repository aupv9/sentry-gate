package com.enterprise.keycloak.federation.audit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Abstract base implementation of AuditStreamerProvider with event buffering
 * 
 * Provides:
 * - Event buffering with configurable max size (default 1000)
 * - Overflow handling (drops oldest events)
 * - Periodic flush (every 5 seconds)
 * - Statistics tracking
 */
public abstract class BufferedAuditStreamerProvider implements AuditStreamerProvider {
    
    private static final Logger logger = LoggerFactory.getLogger(BufferedAuditStreamerProvider.class);
    
    protected static final int DEFAULT_MAX_BUFFER_SIZE = 1000;
    protected static final long DEFAULT_FLUSH_INTERVAL_MS = 5000;
    
    protected final BlockingQueue<FederationEvent> eventBuffer;
    protected final int maxBufferSize;
    protected final ScheduledExecutorService scheduler;
    protected final ExecutorService asyncExecutor;
    
    // Statistics
    protected final AtomicLong eventsStreamed = new AtomicLong(0);
    protected final AtomicLong eventsFailed = new AtomicLong(0);
    protected final AtomicLong eventsDropped = new AtomicLong(0);
    protected final AtomicLong flushCount = new AtomicLong(0);
    protected volatile Long lastSuccessTimestamp;
    protected volatile Long lastFailureTimestamp;
    protected volatile String lastError;
    
    protected volatile boolean closed = false;
    
    public BufferedAuditStreamerProvider() {
        this(DEFAULT_MAX_BUFFER_SIZE, DEFAULT_FLUSH_INTERVAL_MS);
    }
    
    public BufferedAuditStreamerProvider(int maxBufferSize, long flushIntervalMs) {
        this.maxBufferSize = maxBufferSize;
        this.eventBuffer = new LinkedBlockingQueue<>(maxBufferSize);
        this.scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
            Thread t = new Thread(r, "audit-streamer-scheduler");
            t.setDaemon(true);
            return t;
        });
        this.asyncExecutor = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "audit-streamer-async");
            t.setDaemon(true);
            return t;
        });
        
        // Schedule periodic flush
        scheduler.scheduleAtFixedRate(
                this::flushSafely,
                flushIntervalMs,
                flushIntervalMs,
                TimeUnit.MILLISECONDS
        );
    }
    
    @Override
    public void streamEvent(FederationEvent event) throws AuditStreamingException {
        if (closed) {
            throw new AuditStreamingException("Audit streamer is closed");
        }
        
        // Ensure correlation ID is set
        if (event.getCorrelationId() == null) {
            event.setCorrelationId(CorrelationIdGenerator.get());
        }
        
        // Try to add to buffer
        boolean added = eventBuffer.offer(event);
        
        if (!added) {
            // Buffer full, drop oldest event
            FederationEvent dropped = eventBuffer.poll();
            if (dropped != null) {
                eventsDropped.incrementAndGet();
                logger.warn("Event buffer full, dropped oldest event: {}", dropped.getEventType());
            }
            
            // Try again
            added = eventBuffer.offer(event);
            if (!added) {
                eventsDropped.incrementAndGet();
                throw new AuditStreamingException("Failed to buffer event, buffer full");
            }
        }
        
        // Flush if buffer is getting full
        if (eventBuffer.size() >= maxBufferSize * 0.8) {
            flushSafely();
        }
    }
    
    @Override
    public CompletableFuture<Void> streamEventAsync(FederationEvent event) {
        return CompletableFuture.runAsync(() -> {
            try {
                streamEvent(event);
            } catch (AuditStreamingException e) {
                logger.error("Failed to stream event asynchronously", e);
                throw new CompletionException(e);
            }
        }, asyncExecutor);
    }
    
    @Override
    public void flush() {
        if (closed) {
            return;
        }
        
        flushCount.incrementAndGet();
        
        while (!eventBuffer.isEmpty()) {
            FederationEvent event = eventBuffer.poll();
            if (event != null) {
                try {
                    sendEvent(event);
                    eventsStreamed.incrementAndGet();
                    lastSuccessTimestamp = System.currentTimeMillis();
                } catch (Exception e) {
                    eventsFailed.incrementAndGet();
                    lastFailureTimestamp = System.currentTimeMillis();
                    lastError = e.getMessage();
                    logger.error("Failed to send event: {}", event.getEventType(), e);
                    
                    // Try to save to backup if available
                    try {
                        saveToBackup(event);
                    } catch (Exception backupError) {
                        logger.error("Failed to save event to backup", backupError);
                    }
                }
            }
        }
    }
    
    @Override
    public int getBufferSize() {
        return eventBuffer.size();
    }
    
    @Override
    public boolean isHealthy() {
        // Consider unhealthy if too many recent failures
        long recentFailures = eventsFailed.get();
        long recentSuccess = eventsStreamed.get();
        
        if (recentSuccess == 0 && recentFailures > 0) {
            return false;
        }
        
        if (recentSuccess > 0) {
            double failureRate = (double) recentFailures / (recentSuccess + recentFailures);
            return failureRate < 0.5; // Less than 50% failure rate
        }
        
        return true;
    }
    
    @Override
    public AuditStreamingStats getStats() {
        return AuditStreamingStats.builder()
                .eventsStreamed(eventsStreamed.get())
                .eventsFailed(eventsFailed.get())
                .eventsDropped(eventsDropped.get())
                .currentBufferSize(eventBuffer.size())
                .maxBufferSize(maxBufferSize)
                .flushCount(flushCount.get())
                .lastSuccessTimestamp(lastSuccessTimestamp)
                .lastFailureTimestamp(lastFailureTimestamp)
                .lastError(lastError)
                .build();
    }
    
    @Override
    public void close() {
        if (closed) {
            return;
        }
        
        closed = true;
        
        // Flush remaining events
        logger.info("Closing audit streamer, flushing {} remaining events", eventBuffer.size());
        flush();
        
        // Shutdown executors
        scheduler.shutdown();
        asyncExecutor.shutdown();
        
        try {
            if (!scheduler.awaitTermination(10, TimeUnit.SECONDS)) {
                scheduler.shutdownNow();
            }
            if (!asyncExecutor.awaitTermination(10, TimeUnit.SECONDS)) {
                asyncExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            scheduler.shutdownNow();
            asyncExecutor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
    
    /**
     * Send a single event to the target system
     * 
     * Subclasses must implement this to send events to their specific target
     * (Kafka, Elasticsearch, etc.)
     * 
     * @param event The event to send
     * @throws Exception if sending fails
     */
    protected abstract void sendEvent(FederationEvent event) throws Exception;
    
    /**
     * Save an event to backup storage when primary streaming fails
     * 
     * Subclasses can override this to implement backup storage
     * (e.g., local file system)
     * 
     * @param event The event to backup
     * @throws Exception if backup fails
     */
    protected void saveToBackup(FederationEvent event) throws Exception {
        // Default: no backup
        logger.debug("No backup storage configured for event: {}", event.getEventType());
    }
    
    /**
     * Flush with exception handling
     */
    private void flushSafely() {
        try {
            flush();
        } catch (Exception e) {
            logger.error("Error during scheduled flush", e);
        }
    }
}
