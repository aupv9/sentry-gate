package com.enterprise.keycloak.federation.audit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for CorrelationIdGenerator
 */
class CorrelationIdGeneratorTest {
    
    @AfterEach
    void cleanup() {
        CorrelationIdGenerator.clear();
    }
    
    @Test
    void shouldGenerateUniqueCorrelationIds() {
        // When
        String id1 = CorrelationIdGenerator.generate();
        String id2 = CorrelationIdGenerator.generate();
        
        // Then
        assertThat(id1).isNotNull();
        assertThat(id2).isNotNull();
        assertThat(id1).isNotEqualTo(id2);
        assertThat(id1).startsWith("trace-");
        assertThat(id2).startsWith("trace-");
    }
    
    @Test
    void shouldSetAndGetCorrelationId() {
        // Given
        String correlationId = "test-correlation-123";
        
        // When
        CorrelationIdGenerator.set(correlationId);
        String retrieved = CorrelationIdGenerator.get();
        
        // Then
        assertThat(retrieved).isEqualTo(correlationId);
    }
    
    @Test
    void shouldGenerateNewIdIfNotSet() {
        // When
        String id = CorrelationIdGenerator.get();
        
        // Then
        assertThat(id).isNotNull();
        assertThat(id).startsWith("trace-");
    }
    
    @Test
    void shouldClearCorrelationId() {
        // Given
        CorrelationIdGenerator.set("test-123");
        
        // When
        CorrelationIdGenerator.clear();
        String newId = CorrelationIdGenerator.get();
        
        // Then
        assertThat(newId).isNotEqualTo("test-123");
    }
    
    @Test
    void shouldExecuteWithCorrelationId() {
        // Given
        String correlationId = "test-456";
        String[] capturedId = new String[1];
        
        // When
        CorrelationIdGenerator.withCorrelationId(correlationId, () -> {
            capturedId[0] = CorrelationIdGenerator.get();
        });
        
        // Then
        assertThat(capturedId[0]).isEqualTo(correlationId);
    }
    
    @Test
    void shouldRestorePreviousCorrelationIdAfterExecution() {
        // Given
        String originalId = "original-123";
        String temporaryId = "temporary-456";
        CorrelationIdGenerator.set(originalId);
        
        // When
        CorrelationIdGenerator.withCorrelationId(temporaryId, () -> {
            // Inside execution
        });
        String afterExecution = CorrelationIdGenerator.get();
        
        // Then
        assertThat(afterExecution).isEqualTo(originalId);
    }
}
