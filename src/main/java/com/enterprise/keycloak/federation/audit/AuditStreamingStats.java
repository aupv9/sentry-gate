package com.enterprise.keycloak.federation.audit;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Statistics about audit event streaming
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuditStreamingStats {
    
    /**
     * Total number of events successfully streamed
     */
    private long eventsStreamed;
    
    /**
     * Total number of events that failed to stream
     */
    private long eventsFailed;
    
    /**
     * Total number of events dropped due to buffer overflow
     */
    private long eventsDropped;
    
    /**
     * Current buffer size
     */
    private int currentBufferSize;
    
    /**
     * Maximum buffer size
     */
    private int maxBufferSize;
    
    /**
     * Number of flush operations performed
     */
    private long flushCount;
    
    /**
     * Last successful stream timestamp
     */
    private Long lastSuccessTimestamp;
    
    /**
     * Last failure timestamp
     */
    private Long lastFailureTimestamp;
    
    /**
     * Last error message
     */
    private String lastError;
}
