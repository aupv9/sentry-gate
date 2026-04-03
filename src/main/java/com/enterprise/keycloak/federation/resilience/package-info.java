/**
 * Resilience and Circuit Breaker Package
 * 
 * Protects system from cascading failures:
 * - Circuit Breaker: Per-IdP circuit breaker implementation
 * - Resilience Provider: SPI for resilience management
 * - Fallback Strategies: Alternative IdP routing and cached profiles
 * - Health Monitoring: Circuit state tracking and metrics
 */
package com.enterprise.keycloak.federation.resilience;
