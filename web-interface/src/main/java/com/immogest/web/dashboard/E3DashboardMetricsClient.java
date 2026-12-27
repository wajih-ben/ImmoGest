package com.immogest.web.dashboard;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.function.Function;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * Optional, non-blocking client fetching real aggregate counts from E3 microservices
 * for the F-30/F-32 dashboard. Never fabricates metrics when a service is offline.
 */
@Stateless
@TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
public class E3DashboardMetricsClient {

    public static final String BINDING_MAINTENANCE = "java:global/immogest/MaintenanceServiceUrl";
    public static final String BINDING_INCIDENT = "java:global/immogest/IncidentServiceUrl";
    public static final String BINDING_RENT = "java:global/immogest/RentServiceUrl";

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient DEFAULT_HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)).build();

    public record ServiceMetric(boolean available, Long totalCount) {
        public static ServiceMetric unavailable() {
            return new ServiceMetric(false, null);
        }
    }

    public record E3DashboardSummary(
            ServiceMetric interventions,
            ServiceMetric incidents,
            ServiceMetric rentSchedules
    ) {
        public boolean anyAvailable() {
            return interventions.available() || incidents.available() || rentSchedules.available();
        }
    }

    private final Function<String, String> jndiLookup;
    private final HttpClient httpClient;

    public E3DashboardMetricsClient() {
        this(E3DashboardMetricsClient::lookupBinding, DEFAULT_HTTP);
    }

    public E3DashboardMetricsClient(Function<String, String> jndiLookup, HttpClient httpClient) {
        this.jndiLookup = jndiLookup;
        this.httpClient = httpClient;
    }

    public E3DashboardSummary fetchSummary(String jwt, String correlationId) {
        if (jwt == null || jwt.isBlank() || jwt.contains("\r") || jwt.contains("\n")) {
            return new E3DashboardSummary(
                    ServiceMetric.unavailable(),
                    ServiceMetric.unavailable(),
                    ServiceMetric.unavailable()
            );
        }
        String safeCorrelationId = (correlationId == null || correlationId.isBlank()
                || correlationId.contains("\r") || correlationId.contains("\n"))
                ? "dashboard-e3" : correlationId;

        // Resolve bindings on the request thread, launch all requests before waiting for any.
        var maintenance = fetchTotal(BINDING_MAINTENANCE, "/api/v1/maintenance/interventions?page=0&size=1", jwt, safeCorrelationId);
        var incidents = fetchTotal(BINDING_INCIDENT, "/api/v1/incidents?page=0&size=1", jwt, safeCorrelationId);
        var rents = fetchTotal(BINDING_RENT, "/api/v1/rents/loyers?page=0&size=1", jwt, safeCorrelationId);
        CompletableFuture.allOf(maintenance, incidents, rents).join();
        return new E3DashboardSummary(maintenance.join(), incidents.join(), rents.join());
    }

    private CompletableFuture<ServiceMetric> fetchTotal(String binding, String path, String jwt, String correlationId) {
        String baseUrl = jndiLookup.apply(binding);
        if (baseUrl == null || baseUrl.isBlank()) return CompletableFuture.completedFuture(ServiceMetric.unavailable());
        try {
            URI base = URI.create(baseUrl.trim());
            if (!("http".equals(base.getScheme()) || "https".equals(base.getScheme())) || base.getHost() == null)
                return CompletableFuture.completedFuture(ServiceMetric.unavailable());
            HttpRequest req = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(2))
                    .header("Authorization", "Bearer " + jwt).header("X-Correlation-Id", correlationId).GET().build();
            return httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                    .thenApply(resp -> {
                        if (resp.statusCode() != 200 || resp.body() == null || resp.body().isBlank()) return ServiceMetric.unavailable();
                        try {
                            JsonNode root = MAPPER.readTree(resp.body());
                            if (root.has("totalElements") && root.get("totalElements").canConvertToLong())
                                return new ServiceMetric(true, root.get("totalElements").longValue());
                            if (root.isArray()) return new ServiceMetric(true, (long) root.size());
                        } catch (Exception ignored) { }
                        return ServiceMetric.unavailable();
                    }).completeOnTimeout(ServiceMetric.unavailable(), 2200, TimeUnit.MILLISECONDS)
                    .exceptionally(error -> ServiceMetric.unavailable());
        } catch (Exception ignored) {
            return CompletableFuture.completedFuture(ServiceMetric.unavailable());
        }
    }

    private static String lookupBinding(String binding) {
        try {
            Object val = new InitialContext().lookup(binding);
            return val instanceof String s ? s : null;
        } catch (NamingException ignored) {
            return null;
        }
    }
}
