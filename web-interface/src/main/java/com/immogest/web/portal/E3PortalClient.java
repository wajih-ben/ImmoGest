package com.immogest.web.portal;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.immogest.web.dashboard.E3DashboardMetricsClient;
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
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Non-blocking read client for E3 microservice portal views (technician & accountant).
 * Never fabricates data when an E3 service is offline or unconfigured.
 */
@Stateless
@TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
public class E3PortalClient {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final HttpClient DEFAULT_HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(2)).build();

    public record PortalListResult<T>(boolean available, List<T> items) {
        public static <T> PortalListResult<T> unavailable() {
            return new PortalListResult<>(false, List.of());
        }
    }

    public record InterventionItem(
            String id,
            String bienId,
            String incidentId,
            String description,
            String statut,
            String datePlanifiee
    ) {}

    public record IncidentItem(
            String id,
            String bienId,
            String gravite,
            String statut,
            String description
    ) {}

    public record RentCallItem(
            String id,
            String bailId,
            String periode,
            String montantTotal,
            String statut,
            String dateEcheance
    ) {}

    public record OverdueItem(
            String id,
            String appelLoyerId,
            String montantDu,
            String statutGarantie
    ) {}

    private final Function<String, String> jndiLookup;
    private final HttpClient httpClient;

    public E3PortalClient() {
        this(E3PortalClient::lookupBinding, DEFAULT_HTTP);
    }

    public E3PortalClient(Function<String, String> jndiLookup, HttpClient httpClient) {
        this.jndiLookup = jndiLookup;
        this.httpClient = httpClient;
    }

    public record TechnicianPortalData(
            PortalListResult<InterventionItem> interventions,
            PortalListResult<IncidentItem> incidents
    ) {}

    public record AccountantPortalData(
            PortalListResult<RentCallItem> rentCalls,
            PortalListResult<OverdueItem> overdueCases
    ) {}

    public TechnicianPortalData fetchTechnicianPortal(String jwt, String correlationId) {
        var interventionsFuture = fetchList(E3DashboardMetricsClient.BINDING_MAINTENANCE,
                "/api/v1/maintenance/interventions?page=0&size=20",
                jwt, correlationId, E3PortalClient::mapIntervention);
        var incidentsFuture = fetchList(E3DashboardMetricsClient.BINDING_INCIDENT,
                "/api/v1/incidents/prioritaires",
                jwt, correlationId, E3PortalClient::mapIncident);
        CompletableFuture.allOf(interventionsFuture, incidentsFuture).join();
        return new TechnicianPortalData(interventionsFuture.join(), incidentsFuture.join());
    }

    public AccountantPortalData fetchAccountantPortal(String jwt, String correlationId, List<Long> bailIds) {
        var rentCallsFuture = fetchList(E3DashboardMetricsClient.BINDING_RENT,
                "/api/v1/rents/loyers?page=0&size=20",
                jwt, correlationId, E3PortalClient::mapRentCall);
        var overdueFuture = fetchOverdueCasesAsync(jwt, correlationId, bailIds);
        CompletableFuture.allOf(rentCallsFuture, overdueFuture).join();
        return new AccountantPortalData(rentCallsFuture.join(), overdueFuture.join());
    }

    public PortalListResult<InterventionItem> fetchInterventions(String jwt, String correlationId) {
        return fetchList(E3DashboardMetricsClient.BINDING_MAINTENANCE,
                "/api/v1/maintenance/interventions?page=0&size=20",
                jwt, correlationId, E3PortalClient::mapIntervention).join();
    }

    public PortalListResult<IncidentItem> fetchPriorityIncidents(String jwt, String correlationId) {
        return fetchList(E3DashboardMetricsClient.BINDING_INCIDENT,
                "/api/v1/incidents/prioritaires",
                jwt, correlationId, E3PortalClient::mapIncident).join();
    }

    public PortalListResult<RentCallItem> fetchRentCalls(String jwt, String correlationId) {
        return fetchList(E3DashboardMetricsClient.BINDING_RENT,
                "/api/v1/rents/loyers?page=0&size=20",
                jwt, correlationId, E3PortalClient::mapRentCall).join();
    }

    public PortalListResult<OverdueItem> fetchOverdueCases(String jwt, String correlationId, List<Long> bailIds) {
        return fetchOverdueCasesAsync(jwt, correlationId, bailIds).join();
    }

    private CompletableFuture<PortalListResult<OverdueItem>> fetchOverdueCasesAsync(
            String jwt, String correlationId, List<Long> bailIds) {
        if (bailIds == null || bailIds.isEmpty()) {
            return CompletableFuture.completedFuture(new PortalListResult<>(true, List.of()));
        }
        List<Long> distinctIds = bailIds.stream()
                .filter(id -> id != null && id > 0)
                .distinct()
                .limit(10)
                .toList();
        if (distinctIds.isEmpty()) {
            return CompletableFuture.completedFuture(new PortalListResult<>(true, List.of()));
        }
        List<CompletableFuture<PortalListResult<OverdueItem>>> futures = distinctIds.stream()
                .map(bailId -> fetchList(E3DashboardMetricsClient.BINDING_RENT,
                        "/api/v1/rents/impayes?bailId=" + bailId,
                        jwt, correlationId, E3PortalClient::mapOverdue))
                .toList();
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                .thenApply(ignored -> {
                    boolean anyAvailable = false;
                    List<OverdueItem> merged = new ArrayList<>();
                    for (var future : futures) {
                        PortalListResult<OverdueItem> part = future.join();
                        if (part.available()) {
                            anyAvailable = true;
                            merged.addAll(part.items());
                        }
                    }
                    return anyAvailable ? new PortalListResult<>(true, List.copyOf(merged))
                            : PortalListResult.unavailable();
                });
    }

    private static InterventionItem mapIntervention(JsonNode node) {
        return new InterventionItem(
                text(node, "id"),
                text(node, "bienId"),
                text(node, "incidentId"),
                firstText(node, "description", "titre", "objet"),
                text(node, "statut"),
                firstText(node, "dateCreation", "datePlanifiee", "dateIntervention", "createdAt")
        );
    }

    private static IncidentItem mapIncident(JsonNode node) {
        return new IncidentItem(
                text(node, "id"),
                text(node, "bienId"),
                text(node, "gravite"),
                text(node, "statut"),
                firstText(node, "description", "titre")
        );
    }

    private static RentCallItem mapRentCall(JsonNode node) {
        String periode = text(node, "periode");
        if (periode.isBlank()) {
            String mois = text(node, "mois");
            String annee = text(node, "annee");
            if (!mois.isBlank() && !annee.isBlank()) {
                periode = (mois.length() == 1 ? "0" + mois : mois) + "/" + annee;
            } else {
                periode = mois;
            }
        }
        return new RentCallItem(
                text(node, "id"),
                text(node, "bailId"),
                periode,
                firstText(node, "montantTotal", "montant"),
                text(node, "statut"),
                firstText(node, "dateEcheance", "echeance")
        );
    }

    private static OverdueItem mapOverdue(JsonNode node) {
        return new OverdueItem(
                text(node, "id"),
                text(node, "appelLoyerId"),
                firstText(node, "montantCouvert", "montantDu", "montant"),
                firstText(node, "statutGarantie", "statut")
        );
    }

    private <T> CompletableFuture<PortalListResult<T>> fetchList(
            String binding, String path, String jwt, String correlationId, Function<JsonNode, T> mapper) {
        if (jwt == null || jwt.isBlank() || jwt.contains("\r") || jwt.contains("\n")) {
            return CompletableFuture.completedFuture(PortalListResult.unavailable());
        }
        String baseUrl = jndiLookup.apply(binding);
        if (baseUrl == null || baseUrl.isBlank()) {
            return CompletableFuture.completedFuture(PortalListResult.unavailable());
        }
        String safeCid = (correlationId == null || correlationId.isBlank()
                || correlationId.contains("\r") || correlationId.contains("\n"))
                ? "portal-e3" : correlationId;
        try {
            URI base = URI.create(baseUrl.trim());
            if (!("http".equals(base.getScheme()) || "https".equals(base.getScheme())) || base.getHost() == null) {
                return CompletableFuture.completedFuture(PortalListResult.unavailable());
            }
            HttpRequest req = HttpRequest.newBuilder(base.resolve(path)).timeout(Duration.ofSeconds(2))
                    .header("Authorization", "Bearer " + jwt)
                    .header("X-Correlation-Id", safeCid)
                    .GET().build();
            return httpClient.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                    .thenApply(resp -> {
                        if (resp.statusCode() != 200 || resp.body() == null || resp.body().isBlank()) {
                            return PortalListResult.<T>unavailable();
                        }
                        try {
                            JsonNode root = MAPPER.readTree(resp.body());
                            JsonNode array = root.isArray() ? root : root.get("content");
                            if (array == null || !array.isArray()) {
                                return new PortalListResult<T>(true, List.of());
                            }
                            List<T> items = new ArrayList<>(array.size());
                            for (JsonNode item : array) {
                                items.add(mapper.apply(item));
                            }
                            return new PortalListResult<>(true, List.copyOf(items));
                        } catch (Exception ignored) {
                            return PortalListResult.<T>unavailable();
                        }
                    })
                    .completeOnTimeout(PortalListResult.unavailable(), 2200, TimeUnit.MILLISECONDS)
                    .exceptionally(err -> PortalListResult.unavailable());
        } catch (Exception ignored) {
            return CompletableFuture.completedFuture(PortalListResult.unavailable());
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode child = node.get(field);
        return child == null || child.isNull() ? "" : child.asText("");
    }

    private static String firstText(JsonNode node, String... fields) {
        for (String f : fields) {
            String v = text(node, f);
            if (!v.isBlank()) {
                return v;
            }
        }
        return "";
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
