package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;

import com.immogest.ms.apigateway.config.SecurityConfig;
import com.immogest.ms.apigateway.filter.CorrelationIdFilter;
import com.immogest.ms.apigateway.filter.RateLimitFilter;
import com.immogest.ms.discoveryservice.DiscoveryServiceApplication;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@ExtendWith(FeatureReportExtension.class)
@DisplayName("F-27 : Discovery Service (Eureka) & API Gateway (Routage, JWT, X-Correlation-Id)")
class F27Test {

    @Test
    @DisplayName("Discovery Service -> Active @EnableEurekaServer sur le port 8761")
    void discoveryService_hasEurekaServer() throws IOException {
        assertTrue(DiscoveryServiceApplication.class.isAnnotationPresent(EnableEurekaServer.class));
        String yml = Files.readString(Path.of("..", "discovery-service", "src", "main", "resources", "application.yml"));
        assertTrue(yml.contains("8761"));
        assertTrue(yml.contains("register-with-eureka: false"));
    }

    @Test
    @DisplayName("API Gateway -> Declare les 4 routes lb:// (maintenance, incident, rent, notification)")
    void apiGateway_routesConfigured() throws IOException {
        String yml = Files.readString(Path.of("..", "api-gateway", "src", "main", "resources", "application.yml"));
        assertTrue(yml.contains("lb://maintenance-service"));
        assertTrue(yml.contains("Path=/api/v1/maintenance/**"));
        assertTrue(yml.contains("lb://incident-service"));
        assertTrue(yml.contains("Path=/api/v1/incidents/**"));
        assertTrue(yml.contains("lb://rent-service"));
        assertTrue(yml.contains("Path=/api/v1/rents/**"));
        assertTrue(yml.contains("lb://notification-service"));
        assertTrue(yml.contains("Path=/api/v1/notifications/**"));
    }

    @Test
    @DisplayName("CorrelationIdFilter -> Genere un UUID X-Correlation-Id quand absent et le retourne")
    void correlationIdFilter_generatesUuidWhenMissing() {
        CorrelationIdFilter filter = new CorrelationIdFilter();
        MockServerWebExchange exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/api/v1/rents/loyers").build());

        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        String reqHeader = forwarded.get().getRequest().getHeaders().getFirst(CorrelationIdFilter.CORRELATION_HEADER);
        String resHeader = exchange.getResponse().getHeaders().getFirst(CorrelationIdFilter.CORRELATION_HEADER);
        assertNotNull(reqHeader);
        assertFalse(reqHeader.isBlank());
        assertEquals(reqHeader, resHeader);
    }

    @Test
    @DisplayName("CorrelationIdFilter -> Conserve le header X-Correlation-Id existant")
    void correlationIdFilter_preservesExisting() {
        CorrelationIdFilter filter = new CorrelationIdFilter();
        MockServerWebExchange exchange = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/incidents")
                .header(CorrelationIdFilter.CORRELATION_HEADER, "trace-immogest-42")
                .build()
        );

        AtomicReference<ServerWebExchange> forwarded = new AtomicReference<>();
        GatewayFilterChain chain = ex -> {
            forwarded.set(ex);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertEquals("trace-immogest-42", forwarded.get().getRequest().getHeaders().getFirst(CorrelationIdFilter.CORRELATION_HEADER));
        assertEquals("trace-immogest-42", exchange.getResponse().getHeaders().getFirst(CorrelationIdFilter.CORRELATION_HEADER));
    }

    @Test
    @DisplayName("API Gateway SecurityConfig -> Active @EnableWebFluxSecurity pour valider les JWT Clerk")
    void apiGateway_securityEnabled() {
        assertTrue(SecurityConfig.class.isAnnotationPresent(EnableWebFluxSecurity.class));
    }

    @Test
    @DisplayName("API Gateway -> Declare la route immogest-web vers WildFly")
    void apiGateway_wildflyRouteConfigured() throws IOException {
        String yml = Files.readString(Path.of("..", "api-gateway", "src", "main", "resources", "application.yml"));
        assertTrue(yml.contains("id: immogest-web"));
        assertTrue(yml.contains("Path=/immogest/**,/api/v1/**"));
    }

    @Test
    @DisplayName("S-14 RateLimitFilter -> Bloque en 429 apres 100 requetes/minute")
    void rateLimitFilter_blocksAboveLimit() {
        Clock fixedClock = Clock.fixed(Instant.parse("2026-12-27T12:00:00Z"), ZoneOffset.UTC);
        RateLimitFilter filter = new RateLimitFilter(100, fixedClock);
        GatewayFilterChain chain = ex -> Mono.empty();

        for (int i = 0; i < 100; i++) {
            MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/v1/rents/loyers")
                    .header("X-Forwarded-For", "10.0.0.1")
                    .build()
            );
            filter.filter(exchange, chain).block();
            assertNull(exchange.getResponse().getStatusCode());
        }

        MockServerWebExchange blocked = MockServerWebExchange.from(
            MockServerHttpRequest.get("/api/v1/rents/loyers")
                .header("X-Forwarded-For", "10.0.0.1")
                .build()
        );
        filter.filter(blocked, chain).block();
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, blocked.getResponse().getStatusCode());
        assertEquals("60", blocked.getResponse().getHeaders().getFirst(RateLimitFilter.HEADER_RETRY_AFTER));
    }
}
