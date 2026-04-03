# Keycloak Multi-IdP Federation Hub - Docker Image
FROM quay.io/keycloak/keycloak:23.0.7 as builder

# Copy the federation hub extension JAR from providers folder
COPY providers/*.jar /opt/keycloak/providers/

# Build Keycloak with the new provider
RUN /opt/keycloak/bin/kc.sh build

# Final image
FROM quay.io/keycloak/keycloak:23.0.7

# Copy built providers from builder
COPY --from=builder /opt/keycloak/lib/quarkus/ /opt/keycloak/lib/quarkus/
COPY --from=builder /opt/keycloak/providers/ /opt/keycloak/providers/

# Set working directory
WORKDIR /opt/keycloak

# Enable health and metrics
ENV KC_HEALTH_ENABLED=true
ENV KC_METRICS_ENABLED=true
ENV KC_FEATURES=preview

# Expose ports
EXPOSE 8080 8443

# Set entrypoint
ENTRYPOINT ["/opt/keycloak/bin/kc.sh"]
