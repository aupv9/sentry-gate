package com.enterprise.keycloak.federation.tracing;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.SpanKind;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import io.opentelemetry.context.Context;
import io.opentelemetry.context.Scope;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Map;
import java.util.function.Supplier;

/**
 * Distributed tracing utility for federation operations
 * 
 * Provides OpenTelemetry-based tracing for:
 * - Routing decisions
 * - IdP communication
 * - Enrichment API calls
 * - Cache operations
 */
public class FederationTracer {
    
    private static final Logger logger = LoggerFactory.getLogger(FederationTracer.class);
    
    private final Tracer tracer;
    private final boolean enabled;
    
    public FederationTracer(OpenTelemetry openTelemetry, boolean enabled) {
        this.tracer = openTelemetry.getTracer("keycloak-federation-hub", "1.0.0");
        this.enabled = enabled;
    }
    
    /**
     * Create a span for routing decision
     */
    public Span startRoutingSpan(String realm, String emailDomain, String clientId) {
        if (!enabled) {
            return Span.getInvalid();
        }
        
        return tracer.spanBuilder("federation.routing.decision")
                .setSpanKind(SpanKind.INTERNAL)
                .setAttribute("realm", realm)
                .setAttribute("email.domain", emailDomain != null ? emailDomain : "unknown")
                .setAttribute("client.id", clientId != null ? clientId : "unknown")
                .startSpan();
    }
    
    /**
     * Create a span for IdP authentication
     */
    public Span startIdpAuthSpan(String realm, String idpId, String protocol) {
        if (!enabled) {
            return Span.getInvalid();
        }
        
        return tracer.spanBuilder("federation.idp.authenticate")
                .setSpanKind(SpanKind.CLIENT)
                .setAttribute("realm", realm)
                .setAttribute("idp.id", idpId)
                .setAttribute("idp.protocol", protocol)
                .startSpan();
    }
    
    /**
     * Create a span for enrichment API call
     */
    public Span startEnrichmentSpan(String enricherName, String url) {
        if (!enabled) {
            return Span.getInvalid();
        }
        
        return tracer.spanBuilder("federation.enrichment.call")
                .setSpanKind(SpanKind.CLIENT)
                .setAttribute("enricher.name", enricherName)
                .setAttribute("http.url", url)
                .startSpan();
    }
    
    /**
     * Create a span for cache operation
     */
    public Span startCacheSpan(String operation, String key) {
        if (!enabled) {
            return Span.getInvalid();
        }
        
        return tracer.spanBuilder("federation.cache." + operation)
                .setSpanKind(SpanKind.INTERNAL)
                .setAttribute("cache.operation", operation)
                .setAttribute("cache.key", key)
                .startSpan();
    }
    
    /**
     * Execute code within a span
     */
    public <T> T trace(String spanName, Supplier<T> supplier) {
        if (!enabled) {
            return supplier.get();
        }
        
        Span span = tracer.spanBuilder(spanName)
                .setSpanKind(SpanKind.INTERNAL)
                .startSpan();
        
        try (Scope scope = span.makeCurrent()) {
            T result = supplier.get();
            span.setStatus(StatusCode.OK);
            return result;
        } catch (Exception e) {
            span.setStatus(StatusCode.ERROR, e.getMessage());
            span.recordException(e);
            throw e;
        } finally {
            span.end();
        }
    }
    
    /**
     * Execute code within a span with custom attributes
     */
    public <T> T trace(String spanName, Map<String, String> attributes, Supplier<T> supplier) {
        if (!enabled) {
            return supplier.get();
        }
        
        Span span = tracer.spanBuilder(spanName)
                .setSpanKind(SpanKind.INTERNAL)
                .startSpan();
        
        // Add attributes
        attributes.forEach(span::setAttribute);
        
        try (Scope scope = span.makeCurrent()) {
            T result = supplier.get();
            span.setStatus(StatusCode.OK);
            return result;
        } catch (Exception e) {
            span.setStatus(StatusCode.ERROR, e.getMessage());
            span.recordException(e);
            throw e;
        } finally {
            span.end();
        }
    }
    
    /**
     * Execute code within a span (void return)
     */
    public void trace(String spanName, Runnable runnable) {
        if (!enabled) {
            runnable.run();
            return;
        }
        
        Span span = tracer.spanBuilder(spanName)
                .setSpanKind(SpanKind.INTERNAL)
                .startSpan();
        
        try (Scope scope = span.makeCurrent()) {
            runnable.run();
            span.setStatus(StatusCode.OK);
        } catch (Exception e) {
            span.setStatus(StatusCode.ERROR, e.getMessage());
            span.recordException(e);
            throw e;
        } finally {
            span.end();
        }
    }
    
    /**
     * Add event to current span
     */
    public void addEvent(String eventName) {
        if (!enabled) {
            return;
        }
        
        Span currentSpan = Span.current();
        if (currentSpan != null) {
            currentSpan.addEvent(eventName);
        }
    }
    
    /**
     * Add event with attributes to current span
     */
    public void addEvent(String eventName, Map<String, String> attributes) {
        if (!enabled) {
            return;
        }
        
        Span currentSpan = Span.current();
        if (currentSpan != null) {
            io.opentelemetry.api.common.AttributesBuilder builder = 
                io.opentelemetry.api.common.Attributes.builder();
            attributes.forEach(builder::put);
            currentSpan.addEvent(eventName, builder.build());
        }
    }
    
    /**
     * Set attribute on current span
     */
    public void setAttribute(String key, String value) {
        if (!enabled) {
            return;
        }
        
        Span currentSpan = Span.current();
        if (currentSpan != null) {
            currentSpan.setAttribute(key, value);
        }
    }
    
    /**
     * Set error status on current span
     */
    public void setError(Throwable throwable) {
        if (!enabled) {
            return;
        }
        
        Span currentSpan = Span.current();
        if (currentSpan != null) {
            currentSpan.setStatus(StatusCode.ERROR, throwable.getMessage());
            currentSpan.recordException(throwable);
        }
    }
    
    /**
     * Get current trace context for propagation
     */
    public Context getCurrentContext() {
        return Context.current();
    }
    
    /**
     * Check if tracing is enabled
     */
    public boolean isEnabled() {
        return enabled;
    }
}
