package com.immogest.core.integration;

import com.immogest.core.entity.Bail;
import jakarta.ejb.Stateless;
import jakarta.json.Json;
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

/** Synchronous E1/E3 checks required before activating a lease. */
@Stateless
public class LeaseIntegrationClient {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();

    public void requireEligible(long bienId, String jwt, String correlationId) {
        URI uri = endpoint("java:global/immogest/MaintenanceServiceUrl",
                "/api/v1/maintenance/diagnostics/biens/" + bienId + "/eligibility");
        HttpRequest request = request(uri, jwt, correlationId).GET().build();
        HttpResponse<String> response = send(request);
        if (response.statusCode() == 401 || response.statusCode() == 403) {
            throw new SecurityException("Maintenance service rejected caller authorization");
        }
        if (response.statusCode() != 200) {
            throw new ServiceUnavailableException("Diagnostic eligibility could not be verified");
        }
        try (JsonReader reader = Json.createReader(new StringReader(response.body()))) {
            JsonObject body = reader.readObject();
            if (body.getJsonNumber("bienId").longValueExact() != bienId
                    || !body.containsKey("eligibleLocation")) {
                throw new ServiceUnavailableException("Invalid diagnostic eligibility response");
            }
            if (!body.getBoolean("eligibleLocation")) {
                throw new IllegalStateException("Property has expired mandatory diagnostics");
            }
        } catch (IllegalStateException denied) {
            throw denied;
        } catch (RuntimeException invalid) {
            throw unavailable("Invalid diagnostic eligibility response", invalid);
        }
    }

    public void createRentSchedule(Bail lease, String jwt, String correlationId) {
        URI uri = endpoint("java:global/immogest/RentServiceUrl", "/api/v1/rents/schedules");
        String body = Json.createObjectBuilder()
                .add("bailId", lease.getId())
                .add("bienId", lease.getBien().getId())
                .add("locataireId", lease.getLocataire().getId())
                .add("proprietaireId", lease.getBien().getProprietaire().getId())
                .add("dateDebut", lease.getDateDebut().toString())
                .add("dateFin", lease.getDateFin().toString())
                .add("loyerMensuel", lease.getLoyerMensuel())
                .add("chargesMensuelles", lease.getChargesMensuelles())
                .add("idempotencyKey", "bail-" + lease.getId())
                .build().toString();
        HttpRequest request = request(uri, jwt, correlationId)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build();
        int status = send(request).statusCode();
        if (status == 200 || status == 201) {
            return;
        }
        if (status == 400 || status == 422) {
            throw new IllegalStateException("Rent service rejected the lease schedule");
        }
        if (status == 401 || status == 403) {
            throw new SecurityException("Rent service rejected caller authorization");
        }
        throw new ServiceUnavailableException("Rent schedule could not be created");
    }

    private HttpRequest.Builder request(URI uri, String jwt, String correlationId) {
        if (jwt == null || jwt.isBlank() || jwt.length() > 8192
                || jwt.contains("\r") || jwt.contains("\n")
                || correlationId == null || correlationId.isBlank()
                || correlationId.length() > 128
                || correlationId.contains("\r") || correlationId.contains("\n")) {
            throw new IllegalArgumentException("Invalid integration request headers");
        }
        HttpRequest.Builder builder = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(8))
                .header("Authorization", "Bearer " + jwt)
                .header("X-Correlation-Id", correlationId);
        // S-04 : jeton technique service-a-service en plus du JWT
        // utilisateur propage, uniquement s'il est fourni par
        // l'environnement (jamais code en dur). Les services cibles ne
        // l'acceptent que sur leurs endpoints internes dedies.
        String serviceToken = System.getenv("IMMOGEST_SERVICE_TOKEN");
        if (serviceToken != null && !serviceToken.isBlank()
                && !serviceToken.contains("\r") && !serviceToken.contains("\n")) {
            builder.header("X-Immogest-Service-Token", serviceToken.trim());
        }
        return builder;
    }

    private URI endpoint(String binding, String path) {
        try {
            Object value = new InitialContext().lookup(binding);
            if (!(value instanceof String base) || base.isBlank()) {
                throw new ServiceUnavailableException("Service URL binding is invalid");
            }
            URI uri = URI.create(base);
            if (!("http".equals(uri.getScheme()) || "https".equals(uri.getScheme()))
                    || uri.getHost() == null || uri.getUserInfo() != null) {
                throw new ServiceUnavailableException("Service URL binding is invalid");
            }
            return uri.resolve(path);
        } catch (NamingException | IllegalArgumentException invalid) {
            throw unavailable("Service URL binding is missing or invalid", invalid);
        }
    }

    private HttpResponse<String> send(HttpRequest request) {
        try {
            return HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw unavailable("Service call was interrupted", interrupted);
        } catch (java.io.IOException unavailable) {
            throw unavailable("Service is unavailable", unavailable);
        }
    }

    private ServiceUnavailableException unavailable(String message, Throwable cause) {
        ServiceUnavailableException failure = new ServiceUnavailableException(message);
        failure.initCause(cause);
        return failure;
    }
}
