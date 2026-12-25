package com.immogest.core.integration;

import com.immogest.core.dto.PropertyHistoryEntryDto;
import jakarta.ejb.Stateless;
import jakarta.json.Json;
import jakarta.json.JsonArray;
import jakarta.json.JsonObject;
import jakarta.json.JsonReader;
import jakarta.ws.rs.ServiceUnavailableException;

import javax.naming.InitialContext;
import javax.naming.NamingException;
import java.io.StringReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Reads the E3-owned portions of F-03 through their authorized REST APIs. */
@Stateless
public class PropertyHistoryIntegrationClient {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    public List<PropertyHistoryEntryDto> interventions(long bienId, int limit,
                                                        String jwt, String correlationId) {
        JsonArray content = content("java:global/immogest/MaintenanceServiceUrl",
                "/api/v1/maintenance/interventions?bienId=" + bienId + "&page=0&size=" + limit,
                jwt, correlationId);
        List<PropertyHistoryEntryDto> entries = new ArrayList<>();
        try {
            for (JsonObject item : content.getValuesAs(JsonObject.class)) {
                requireId(item, "bienId", bienId);
                entries.add(new PropertyHistoryEntryDto("INTERVENTION", id(item),
                        date(item, "dateCreation"), item.getString("titre"), item.getString("statut")));
            }
        } catch (RuntimeException invalid) {
            throw unavailable("Invalid intervention history response", invalid);
        }
        return entries;
    }

    public List<PropertyHistoryEntryDto> incidents(long bienId, int limit,
                                                    String jwt, String correlationId) {
        JsonArray content = content("java:global/immogest/IncidentServiceUrl",
                "/api/v1/incidents?bienId=" + bienId + "&page=0&size=" + limit,
                jwt, correlationId);
        List<PropertyHistoryEntryDto> entries = new ArrayList<>();
        try {
            for (JsonObject item : content.getValuesAs(JsonObject.class)) {
                requireId(item, "bienId", bienId);
                entries.add(new PropertyHistoryEntryDto("INCIDENT", id(item),
                        date(item, "dateDeclaration"), item.getString("reference"), item.getString("statut")));
            }
        } catch (RuntimeException invalid) {
            throw unavailable("Invalid incident history response", invalid);
        }
        return entries;
    }

    public List<PropertyHistoryEntryDto> rents(long bailId, int limit,
                                                String jwt, String correlationId) {
        JsonArray content = content("java:global/immogest/RentServiceUrl",
                "/api/v1/rents/loyers?bailId=" + bailId + "&page=0&size=" + limit,
                jwt, correlationId);
        List<PropertyHistoryEntryDto> entries = new ArrayList<>();
        try {
            for (JsonObject item : content.getValuesAs(JsonObject.class)) {
                requireId(item, "bailId", bailId);
                LocalDate due = date(item, "dateEcheance");
                entries.add(new PropertyHistoryEntryDto("LOYER", id(item), due,
                        due.getYear() + "-" + String.format("%02d", due.getMonthValue()),
                        item.getString("statut")));
            }
        } catch (RuntimeException invalid) {
            throw unavailable("Invalid rent history response", invalid);
        }
        return entries;
    }

    private JsonArray content(String binding, String path, String jwt, String correlationId) {
        if (jwt == null || jwt.isBlank() || jwt.length() > 8192 || jwt.contains("\r") || jwt.contains("\n")
                || correlationId == null || correlationId.isBlank() || correlationId.length() > 128
                || correlationId.contains("\r") || correlationId.contains("\n")) {
            throw new IllegalArgumentException("Invalid history request headers");
        }
        URI uri = endpoint(binding, path);
        HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + jwt)
                .header("X-Correlation-Id", correlationId).GET().build();
        try {
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401 || response.statusCode() == 403) {
                throw new SecurityException("History service rejected caller authorization");
            }
            if (response.statusCode() != 200) {
                throw new ServiceUnavailableException("History service returned " + response.statusCode());
            }
            try (JsonReader reader = Json.createReader(new StringReader(response.body()))) {
                JsonArray content = reader.readObject().getJsonArray("content");
                if (content == null) {
                    throw new ServiceUnavailableException("History response has no content page");
                }
                return content;
            }
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw unavailable("History request was interrupted", interrupted);
        } catch (java.io.IOException failure) {
            throw unavailable("History service is unavailable", failure);
        } catch (jakarta.json.JsonException | ClassCastException invalid) {
            throw unavailable("Invalid history response", invalid);
        }
    }

    private URI endpoint(String binding, String path) {
        try {
            Object value = new InitialContext().lookup(binding);
            if (!(value instanceof String base) || base.isBlank()) {
                throw new ServiceUnavailableException("History service URL binding is invalid");
            }
            URI uri = URI.create(base);
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null) {
                throw new ServiceUnavailableException("History service URL binding is invalid");
            }
            return uri.resolve(path);
        } catch (NamingException | IllegalArgumentException invalid) {
            throw unavailable("History service URL binding is missing or invalid", invalid);
        }
    }

    private long id(JsonObject item) {
        long id = item.getJsonNumber("id").longValueExact();
        if (id <= 0) {
            throw new ServiceUnavailableException("Invalid history entry ID");
        }
        return id;
    }

    private void requireId(JsonObject item, String field, long expected) {
        if (item.getJsonNumber(field).longValueExact() != expected) {
            throw new ServiceUnavailableException("History entry belongs to another record");
        }
    }

    private LocalDate date(JsonObject item, String field) {
        return LocalDate.parse(item.getString(field).substring(0, 10));
    }

    private ServiceUnavailableException unavailable(String message, Throwable cause) {
        ServiceUnavailableException failure = new ServiceUnavailableException(message);
        failure.initCause(cause);
        return failure;
    }
}
