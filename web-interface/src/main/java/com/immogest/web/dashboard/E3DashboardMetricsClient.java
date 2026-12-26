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

        return new E3DashboardSummary(
                fetchTotal(BINDING_MAINTENANCE, "/api/v1/maintenance/interventions?page=0&size=1", jwt, safeCorrelationId),
                fetchTotal(BINDING_INCIDENT, "/api/v1/incidents?page=0&size=1", jwt, safeCorrelationId),
                fetchTotal(BINDING_RENT, "/api/v1/rents/loyers?page=0&size=1", jwt, safeCorrelationId)
        );
    }

    private ServiceMetric fetchTotal(String binding, String path, String jwt, String correlationId) {
        String baseUrl = jndiLookup.apply(binding);
        if (baseUrl == null || baseUrl.isBlank()) {
            return ServiceMetric.unavailable();
        }
        try {
            URI base = URI.create(baseUrl.trim());
            if (!("http".equals(base.getScheme()) || "https".equals(base.getScheme())) || base.getHost() == null) {
                return ServiceMetric.unavailable();
            }
            HttpRequest req = HttpRequest.newBuilder(base.resolve(path))
                    .timeout(Duration.ofSeconds(2))
                    .header("Authorization", "Bearer " + jwt)
                    .header("X-Correlation-Id", correlationId)
                    .GET()
                    .build();
            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200 || resp.body() == null || resp.body().isBlank()) {
                return ServiceMetric.unavailable();
            }
            JsonNode root = MAPPER.readTree(resp.body());
            if (root.has("totalElements") && root.get("totalElements").canConvertToLong()) {
                return new ServiceMetric(true, root.get("totalElements").longValue());
            }
            if (root.isArray()) {
                return new ServiceMetric(true, (long) root.size());
            }
            return ServiceMetric.unavailable();
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            return ServiceMetric.unavailable();
        } catch (Exception ignored) {
            return ServiceMetric.unavailable();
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
