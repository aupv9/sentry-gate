package com.enterprise.keycloak.federation.resilience;

import com.enterprise.keycloak.federation.protocol.CircuitBreakerAlert;
import com.enterprise.keycloak.federation.protocol.CircuitBreakerAlertEmitter;
import com.enterprise.keycloak.federation.protocol.LoggingCircuitBreakerAlertEmitter;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.Retry;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.timelimiter.TimeLimiter;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.keycloak.models.KeycloakSession;

import java.time.Instant;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.function.Supplier;

/**
 * Default implementation of ResilienceProvider using Resilience4j
 */
@Slf4j
public class DefaultResilienceProvider implements ResilienceProvider {
    
    private final KeycloakSession session;
    private final CircuitBreakerRegistry circuitBreakerRegistry;
    private final RetryRegistry retryRegistry;
    private final TimeLimiterRegistry timeLimiterRegistry;
    private final MeterRegistry meterRegistry;
    private final ScheduledExecutorService executorService;
    private final ResilienceConfig defaultIdPConfig;
    private final ResilienceConfig defaultEnrichmentConfig;
    private final CircuitBreakerAlertEmitter alertEmitter;
    
    public DefaultResilienceProvider(KeycloakSession session) {
        this(session, new LoggingCircuitBreakerAlertEmitter());
    }
    
    public DefaultResilienceProvider(KeycloakSession session, CircuitBreakerAlertEmitter alertEmitter) {
        this.session = session;
        this.meterRegistry = new SimpleMeterRegistry();
        this.executorService = Executors.newScheduledThreadPool(10);
        this.alertEmitter = alertEmitter;
        
        // Load default configurations
        this.defaultIdPConfig = ResilienceConfig.defaultIdPConfig();
        this.defaultEnrichmentConfig = ResilienceConfig.defaultEnrichmentConfig();
        
        // Initialize registries with default configurations
        this.circuitBreakerRegistry = CircuitBreakerRegistry.of(
                createCircuitBreakerConfig(defaultIdPConfig)
        );
        
        this.retryRegistry = RetryRegistry.of(
                createRetryConfig(defaultIdPConfig)
        );
        
        this.timeLimiterRegistry = TimeLimiterRegistry.of(
                createTimeLimiterConfig(defaultIdPConfig)
        );
        
        log.info("ResilienceProvider initialized with default configurations");
    }
    
    private CircuitBreakerConfig createCircuitBreakerConfig(ResilienceConfig config) {
        return CircuitBreakerConfig.custom()
                .failureRateThreshold(config.getFailureRateThreshold())
                .slowCallRateThreshold(config.getSlowCallRateThreshold())
                .slowCallDurationThreshold(config.getSlowCallDurationThreshold())
                .minimumNumberOfCalls(config.getMinimumNumberOfCalls())
                .slidingWindowSize(config.getSlidingWindowSize())
                .waitDurationInOpenState(config.getWaitDurationInOpenState())
                .permittedNumberOfCallsInHalfOpenState(config.getPermittedNumberOfCallsInHalfOpenState())
                .recordExceptions(Exception.class)
                .build();
    }
    
    private RetryConfig createRetryConfig(ResilienceConfig config) {
        return RetryConfig.custom()
                .maxAttempts(config.getMaxRetryAttempts())
                .waitDuration(config.getRetryWaitDuration())
                .retryExceptions(Exception.class)
                .build();
    }
    
    private TimeLimiterConfig createTimeLimiterConfig(ResilienceConfig config) {
        return TimeLimiterConfig.custom()
                .timeoutDuration(config.getTimeoutDuration())
                .build();
    }
    
    @Override
    public CircuitBreaker getCircuitBreaker(String idpId) {
        String name = "idp-" + idpId;
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(name);
        
        // Register event listeners for logging and alerting
        circuitBreaker.getEventPublisher()
                .onStateTransition(event -> {
                    CircuitBreaker.State fromState = event.getStateTransition().getFromState();
                    CircuitBreaker.State toState = event.getStateTransition().getToState();
                    
                    log.warn("Circuit breaker state transition for IdP {}: {} -> {}",
                            idpId, fromState, toState);
                    
                    // Emit alerts based on state transitions
                    emitStateTransitionAlert(idpId, fromState, toState, circuitBreaker);
                })
                .onError(event -> {
                    log.error("Circuit breaker error for IdP {}: {}",
                            idpId, event.getThrowable().getMessage());
                })
                .onCallNotPermitted(event -> {
                    log.warn("Circuit breaker call not permitted for IdP {} - circuit is OPEN", idpId);
                })
                .onFailureRateExceeded(event -> {
                    log.error("Circuit breaker failure rate exceeded for IdP {}: {}%",
                            idpId, event.getFailureRate());
                })
                .onSlowCallRateExceeded(event -> {
                    log.warn("Circuit breaker slow call rate exceeded for IdP {}: {}%",
                            idpId, event.getSlowCallRate());
                });
        
        return circuitBreaker;
    }
    
    /**
     * Emit alert when circuit breaker state changes.
     */
    private void emitStateTransitionAlert(String idpId, CircuitBreaker.State fromState, 
                                           CircuitBreaker.State toState, CircuitBreaker circuitBreaker) {
        try {
            CircuitBreaker.Metrics metrics = circuitBreaker.getMetrics();
            
            // Emit specific alerts based on state transition
            if (toState == CircuitBreaker.State.OPEN) {
                // Circuit opened - critical alert
                alertEmitter.emitCircuitOpenedAlert(
                        idpId,
                        "state_transition",
                        metrics.getNumberOfFailedCalls(),
                        metrics.getFailureRate()
                );
            } else if (toState == CircuitBreaker.State.HALF_OPEN) {
                // Circuit testing recovery
                alertEmitter.emitCircuitHalfOpenAlert(idpId);
            } else if (toState == CircuitBreaker.State.CLOSED && fromState != CircuitBreaker.State.CLOSED) {
                // Circuit recovered
                alertEmitter.emitCircuitClosedAlert(idpId);
            }
        } catch (Exception e) {
            log.error("Failed to emit state transition alert for IdP {}", idpId, e);
        }
    }
    
    @Override
    public CircuitBreaker getEnrichmentCircuitBreaker(String enricherId) {
        String name = "enrichment-" + enricherId;
        
        // Create circuit breaker with enrichment-specific config if not exists
        if (!circuitBreakerRegistry.find(name).isPresent()) {
            CircuitBreakerConfig enrichmentConfig = createCircuitBreakerConfig(defaultEnrichmentConfig);
            circuitBreakerRegistry.addConfiguration(name, enrichmentConfig);
        }
        
        CircuitBreaker circuitBreaker = circuitBreakerRegistry.circuitBreaker(name);
        
        // Register event listeners with alerting
        circuitBreaker.getEventPublisher()
                .onStateTransition(event -> {
                    CircuitBreaker.State fromState = event.getStateTransition().getFromState();
                    CircuitBreaker.State toState = event.getStateTransition().getToState();
                    
                    log.warn("Circuit breaker state transition for enrichment {}: {} -> {}",
                            enricherId, fromState, toState);
                    
                    // Emit alerts for enrichment circuit breaker
                    emitEnrichmentStateTransitionAlert(enricherId, fromState, toState, circuitBreaker);
                })
                .onError(event -> {
                    log.error("Circuit breaker error for enrichment {}: {}",
                            enricherId, event.getThrowable().getMessage());
                })
                .onCallNotPermitted(event -> {
                    log.warn("Circuit breaker call not permitted for enrichment {} - circuit is OPEN", enricherId);
                });
        
        return circuitBreaker;
    }
    
    /**
     * Emit alert when enrichment circuit breaker state changes.
     */
    private void emitEnrichmentStateTransitionAlert(String enricherId, CircuitBreaker.State fromState,
                                                     CircuitBreaker.State toState, CircuitBreaker circuitBreaker) {
        try {
            CircuitBreaker.Metrics metrics = circuitBreaker.getMetrics();
            
            if (toState == CircuitBreaker.State.OPEN) {
                CircuitBreakerAlert alert = CircuitBreakerAlert.builder()
                        .idpId("enrichment-" + enricherId)
                        .operation("enrichment")
                        .state("OPEN")
                        .timestamp(Instant.now())
                        .message(String.format("Circuit breaker OPENED for enrichment %s. Failure count: %d, Failure rate: %.2f%%",
                                enricherId, metrics.getNumberOfFailedCalls(), metrics.getFailureRate()))
                        .severity("WARNING")
                        .failureCount((long) metrics.getNumberOfFailedCalls())
                        .failureRate(metrics.getFailureRate())
                        .build();
                
                alertEmitter.emitAlert(alert);
            } else if (toState == CircuitBreaker.State.CLOSED && fromState != CircuitBreaker.State.CLOSED) {
                CircuitBreakerAlert alert = CircuitBreakerAlert.builder()
                        .idpId("enrichment-" + enricherId)
                        .state("CLOSED")
                        .timestamp(Instant.now())
                        .message(String.format("Circuit breaker CLOSED for enrichment %s. Service recovered.", enricherId))
                        .severity("INFO")
                        .build();
                
                alertEmitter.emitAlert(alert);
            }
        } catch (Exception e) {
            log.error("Failed to emit enrichment state transition alert for {}", enricherId, e);
        }
    }
    
    @Override
    public Retry getRetry(String idpId) {
        String name = "idp-" + idpId;
        return retryRegistry.retry(name);
    }
    
    @Override
    public TimeLimiter getTimeLimiter(String idpId) {
        String name = "idp-" + idpId;
        return timeLimiterRegistry.timeLimiter(name);
    }
    
    @Override
    public <T> T executeWithCircuitBreaker(String idpId, Supplier<T> supplier) {
        CircuitBreaker circuitBreaker = getCircuitBreaker(idpId);
        Supplier<T> decoratedSupplier = CircuitBreaker.decorateSupplier(circuitBreaker, supplier);
        
        try {
            return decoratedSupplier.get();
        } catch (Exception e) {
            log.error("Circuit breaker execution failed for IdP {}: {}", idpId, e.getMessage());
            throw new ResilienceException("IdP communication failed: " + idpId, e);
        }
    }
    
    @Override
    public <T> T executeWithCircuitBreakerAndRetry(String idpId, Supplier<T> supplier) {
        CircuitBreaker circuitBreaker = getCircuitBreaker(idpId);
        Retry retry = getRetry(idpId);
        
        Supplier<T> decoratedSupplier = CircuitBreaker.decorateSupplier(circuitBreaker,
                Retry.decorateSupplier(retry, supplier));
        
        try {
            return decoratedSupplier.get();
        } catch (Exception e) {
            log.error("Circuit breaker with retry execution failed for IdP {}: {}", idpId, e.getMessage());
            throw new ResilienceException("IdP communication failed after retries: " + idpId, e);
        }
    }
    
    @Override
    public <T> CompletableFuture<T> executeAsync(String idpId, Callable<T> callable) {
        CircuitBreaker circuitBreaker = getCircuitBreaker(idpId);
        TimeLimiter timeLimiter = getTimeLimiter(idpId);
        
        Supplier<CompletableFuture<T>> futureSupplier = () -> 
                CompletableFuture.supplyAsync(() -> {
                    try {
                        return callable.call();
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                }, executorService);
        
        Callable<T> decoratedCallable = TimeLimiter.decorateFutureSupplier(timeLimiter, futureSupplier);
        decoratedCallable = CircuitBreaker.decorateCallable(circuitBreaker, decoratedCallable);
        
        try {
            return CompletableFuture.completedFuture(decoratedCallable.call());
        } catch (Exception e) {
            log.error("Async execution failed for IdP {}: {}", idpId, e.getMessage());
            return CompletableFuture.failedFuture(new ResilienceException("Async IdP call failed: " + idpId, e));
        }
    }
    
    @Override
    public <T> T executeEnrichment(String enricherId, Supplier<T> supplier, boolean optional) {
        CircuitBreaker circuitBreaker = getEnrichmentCircuitBreaker(enricherId);
        
        // Check if circuit is open and enrichment is optional
        if (optional && circuitBreaker.getState() == CircuitBreaker.State.OPEN) {
            log.warn("Circuit breaker is OPEN for optional enrichment {}, skipping", enricherId);
            return null;
        }
        
        Supplier<T> decoratedSupplier = CircuitBreaker.decorateSupplier(circuitBreaker, supplier);
        
        try {
            return decoratedSupplier.get();
        } catch (Exception e) {
            if (optional) {
                log.warn("Optional enrichment {} failed, continuing without it: {}", 
                        enricherId, e.getMessage());
                return null;
            } else {
                log.error("Required enrichment {} failed: {}", enricherId, e.getMessage());
                throw new ResilienceException("Required enrichment failed: " + enricherId, e);
            }
        }
    }
    
    @Override
    public String getCircuitBreakerState(String idpId) {
        CircuitBreaker circuitBreaker = getCircuitBreaker(idpId);
        return circuitBreaker.getState().name();
    }
    
    @Override
    public CircuitBreakerMetrics getCircuitBreakerMetrics(String idpId) {
        CircuitBreaker circuitBreaker = getCircuitBreaker(idpId);
        CircuitBreaker.Metrics metrics = circuitBreaker.getMetrics();
        
        return CircuitBreakerMetrics.builder()
                .state(circuitBreaker.getState().name())
                .failureCount(metrics.getNumberOfFailedCalls())
                .successCount(metrics.getNumberOfSuccessfulCalls())
                .notPermittedCount(metrics.getNumberOfNotPermittedCalls())
                .failureRate(metrics.getFailureRate())
                .bufferedCalls(metrics.getNumberOfBufferedCalls())
                .failedCalls(metrics.getNumberOfFailedCalls())
                .build();
    }
    
    @Override
    public void resetCircuitBreaker(String idpId) {
        CircuitBreaker circuitBreaker = getCircuitBreaker(idpId);
        circuitBreaker.reset();
        log.info("Circuit breaker reset for IdP: {}", idpId);
    }
    
    @Override
    public void openCircuitBreaker(String idpId) {
        CircuitBreaker circuitBreaker = getCircuitBreaker(idpId);
        circuitBreaker.transitionToOpenState();
        log.warn("Circuit breaker manually opened for IdP: {}", idpId);
    }
    
    @Override
    public void close() {
        if (executorService != null && !executorService.isShutdown()) {
            executorService.shutdown();
            log.info("ResilienceProvider executor service shut down");
        }
    }
}
