package com.enterprise.keycloak.federation.tracing;

import io.opentelemetry.api.OpenTelemetry;
import io.opentelemetry.api.common.Attributes;
import io.opentelemetry.exporter.jaeger.JaegerGrpcSpanExporter;
import io.opentelemetry.exporter.zipkin.ZipkinSpanExporter;
import io.opentelemetry.sdk.OpenTelemetrySdk;
import io.opentelemetry.sdk.resources.Resource;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.BatchSpanProcessor;
import io.opentelemetry.sdk.trace.export.SpanExporter;
// import io.opentelemetry.semconv.resource.attributes.ResourceAttributes;
import org.keycloak.Config;
import org.keycloak.models.KeycloakSession;
import org.keycloak.models.KeycloakSessionFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Factory for creating DefaultFederationTracingProvider instances
 */
public class DefaultFederationTracingProviderFactory implements FederationTracingProviderFactory {
    
    private static final Logger logger = LoggerFactory.getLogger(DefaultFederationTracingProviderFactory.class);
    private static final String PROVIDER_ID = "default";
    
    private OpenTelemetry openTelemetry;
    private boolean enabled;
    private SdkTracerProvider tracerProvider;
    
    @Override
    public FederationTracingProvider create(KeycloakSession session) {
        return new DefaultFederationTracingProvider(session, openTelemetry, enabled);
    }
    
    @Override
    public void init(Config.Scope config) {
        // Check if tracing is enabled
        enabled = config.getBoolean("enabled", false);
        
        if (!enabled) {
            logger.info("Distributed tracing is disabled");
            openTelemetry = OpenTelemetry.noop();
            return;
        }
        
        // Get exporter configuration
        String exporterType = config.get("exporter", "jaeger");
        String serviceName = config.get("serviceName", "keycloak-federation-hub");
        
        try {
            // Create resource with service name
            Resource resource = Resource.getDefault()
                    .merge(Resource.create(Attributes.of(
                            io.opentelemetry.api.common.AttributeKey.stringKey("service.name"), serviceName
                    )));
            
            // Create span exporter based on type
            SpanExporter spanExporter = createSpanExporter(exporterType, config);
            
            // Create tracer provider
            tracerProvider = SdkTracerProvider.builder()
                    .addSpanProcessor(BatchSpanProcessor.builder(spanExporter).build())
                    .setResource(resource)
                    .build();
            
            // Build OpenTelemetry instance
            openTelemetry = OpenTelemetrySdk.builder()
                    .setTracerProvider(tracerProvider)
                    .buildAndRegisterGlobal();
            
            logger.info("Distributed tracing initialized: exporter={}, serviceName={}", 
                    exporterType, serviceName);
            
        } catch (Exception e) {
            logger.error("Failed to initialize distributed tracing, using noop", e);
            openTelemetry = OpenTelemetry.noop();
            enabled = false;
        }
    }
    
    @Override
    public void postInit(KeycloakSessionFactory factory) {
        // No post-initialization needed
    }
    
    @Override
    public void close() {
        if (tracerProvider != null) {
            try {
                tracerProvider.close();
            } catch (Exception e) {
                logger.error("Error closing tracer provider", e);
            }
        }
    }
    
    @Override
    public String getId() {
        return PROVIDER_ID;
    }
    
    /**
     * Create span exporter based on configuration
     */
    private SpanExporter createSpanExporter(String exporterType, Config.Scope config) {
        switch (exporterType.toLowerCase()) {
            case "jaeger":
                String jaegerEndpoint = config.get("jaeger.endpoint", "http://localhost:14250");
                logger.info("Using Jaeger exporter: endpoint={}", jaegerEndpoint);
                return JaegerGrpcSpanExporter.builder()
                        .setEndpoint(jaegerEndpoint)
                        .build();
                
            case "zipkin":
                String zipkinEndpoint = config.get("zipkin.endpoint", "http://localhost:9411/api/v2/spans");
                logger.info("Using Zipkin exporter: endpoint={}", zipkinEndpoint);
                return ZipkinSpanExporter.builder()
                        .setEndpoint(zipkinEndpoint)
                        .build();
                
            default:
                logger.warn("Unknown exporter type: {}, using Jaeger", exporterType);
                return JaegerGrpcSpanExporter.builder()
                        .setEndpoint("http://localhost:14250")
                        .build();
        }
    }
}
