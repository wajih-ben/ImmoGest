package com.immogest.web.admin;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.immogest.web.config.WebAppConfig;
import com.immogest.web.security.Role;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Server-side client for the Clerk Backend API (F-33 user provisioning and
 * role synchronization, 0.76). Uses CLERK_SECRET_KEY strictly on the server,
 * read from the environment by WebAppConfig, and never logs secret values
 * or passwords.
 */
public class ClerkAdminClient {

    public record SyncResult(boolean synced, String statusCode) {
    }

    public record CreatedUser(String clerkId, String statusCode) {
        public boolean created() {
            return clerkId != null && !clerkId.isBlank();
        }
    }

    public record RoleLookup(boolean found, String role, String statusCode) {
    }

    public record BanLookup(boolean found, boolean banned, String statusCode) {
    }

    public record ApiResponse(int status, String body) {
    }

    @FunctionalInterface
    public interface ClerkTransport {
        ApiResponse send(String method, String path, String secretKey, String jsonPayload);
    }

    @FunctionalInterface
    public interface MetadataPatchTransport {
        int patch(String clerkUserId, String secretKey, String jsonPayload);
    }

    private static final Logger LOGGER = Logger.getLogger(ClerkAdminClient.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern SAFE_CLERK_USER_ID = Pattern.compile("^[A-Za-z0-9_.-]{3,100}$");

    private final WebAppConfig config;
    private final ClerkTransport transport;

    public ClerkAdminClient() {
        this(new WebAppConfig(), new HttpClerkTransport());
    }

    public ClerkAdminClient(WebAppConfig config, ClerkTransport transport) {
        this.config = config;
        this.transport = transport;
    }

    public ClerkAdminClient(WebAppConfig config, MetadataPatchTransport patchTransport) {
        this.config = config;
        this.transport = (method, path, secretKey, payload) -> {
            if (!"PATCH".equals(method) || !path.endsWith("/metadata")) {
                return new ApiResponse(0, null);
            }
            String userId = path.substring("/v1/users/".length(),
                    path.length() - "/metadata".length());
            return new ApiResponse(patchTransport.patch(userId, secretKey, payload), null);
        };
    }

    public SyncResult syncUserRole(String clerkUserId, String role) {
        if (role == null || !Role.ALL.contains(role)) {
            throw new IllegalArgumentException("Unsupported role for Clerk metadata sync");
        }
        String trimmedId = validIdOrNull(clerkUserId);
        if (trimmedId == null) {
            return new SyncResult(false, clerkUserId == null || clerkUserId.isBlank()
                    ? "no_clerk_id" : "invalid_clerk_id");
        }
        String secretKey = secretOrNull();
        if (secretKey == null) {
            return new SyncResult(false, "no_secret");
        }
        try {
            String payload = MAPPER.writeValueAsString(Map.of(
                    "public_metadata", Map.of("role", role)
            ));
            ApiResponse response = transport.send("PATCH",
                    "/v1/users/" + encode(trimmedId) + "/metadata", secretKey, payload);
            if (isSuccess(response.status())) {
                return new SyncResult(true, "ok");
            }
            LOGGER.log(Level.WARNING, "Clerk metadata sync failed with HTTP status={0} for user={1}",
                    new Object[]{response.status(), trimmedId});
            return new SyncResult(false, "remote_error");
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Clerk metadata sync exception for user=" + trimmedId
                    + ": " + ex.getClass().getSimpleName());
            return new SyncResult(false, "remote_error");
        }
    }

    /**
     * Creates the Clerk account with its role already in public_metadata, so
     * the first session JWT carries the role claim. The password is supplied
     * by the caller, sent once over HTTPS, and never logged or stored here.
     */
    public CreatedUser createUser(String email, String firstName, String lastName,
                                  String password, String role) {
        if (role == null || !Role.ALL.contains(role)) {
            throw new IllegalArgumentException("Unsupported role for Clerk user creation");
        }
        if (email == null || email.isBlank() || password == null || password.length() < 8) {
            throw new IllegalArgumentException("Email and an 8+ character password are required");
        }
        String secretKey = secretOrNull();
        if (secretKey == null) {
            return new CreatedUser(null, "no_secret");
        }
        try {
            String payload = MAPPER.writeValueAsString(Map.of(
                    "email_address", List.of(email.trim()),
                    "username", deriveUsername(email),
                    "first_name", firstName == null ? "" : firstName.trim(),
                    "last_name", lastName == null ? "" : lastName.trim(),
                    "password", password,
                    "public_metadata", Map.of("role", role)
            ));   
            ApiResponse response = transport.send("POST", "/v1/users", secretKey, payload);
            if (!isSuccess(response.status()) || response.body() == null) {
                LOGGER.log(Level.WARNING,
                        "Clerk user creation failed with HTTP status={0} code={1}",
                        new Object[]{response.status(), errorCode(response.body())});
                String code = response.status() >= 400 && response.status() < 500
                        ? errorCode(response.body()) : "remote_error";
                return new CreatedUser(null, "unknown".equals(code) || "none".equals(code)
                        ? "remote_error" : code);
            }
            JsonNode root = MAPPER.readTree(response.body());
            String id = root.path("id").asText(null);
            if (id == null || id.isBlank()) {
                return new CreatedUser(null, "remote_error");
            }
            return new CreatedUser(id, "ok");
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Clerk user creation exception: "
                    + ex.getClass().getSimpleName());
            return new CreatedUser(null, "remote_error");
        }
    }

    /** Reads back public_metadata.role to reconcile Clerk with the local row. */
    public RoleLookup getUserRole(String clerkUserId) {
        String trimmedId = validIdOrNull(clerkUserId);
        if (trimmedId == null) {
            return new RoleLookup(false, null, "invalid_clerk_id");
        }
        String secretKey = secretOrNull();
        if (secretKey == null) {
            return new RoleLookup(false, null, "no_secret");
        }
        try {
            ApiResponse response = transport.send("GET",
                    "/v1/users/" + encode(trimmedId), secretKey, null);
            if (response.status() == 404) {
                return new RoleLookup(false, null, "not_found");
            }
            if (!isSuccess(response.status()) || response.body() == null) {
                return new RoleLookup(false, null, "remote_error");
            }
            JsonNode root = MAPPER.readTree(response.body());
            String role = root.path("public_metadata").path("role").asText(null);
            return new RoleLookup(true, Role.normalize(role).orElse(null), "ok");
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Clerk user read exception: "
                    + ex.getClass().getSimpleName());
            return new RoleLookup(false, null, "remote_error");
        }
    }

    /**
     * Bans or unbans the Clerk account (0.77). A banned user cannot sign in
     * and existing sessions are revoked by Clerk; the local actif flag stays
     * the authoritative barrier even if this call fails.
     */
    public SyncResult setUserBanned(String clerkUserId, boolean banned) {
        String trimmedId = validIdOrNull(clerkUserId);
        if (trimmedId == null) {
            return new SyncResult(false, clerkUserId == null || clerkUserId.isBlank()
                    ? "no_clerk_id" : "invalid_clerk_id");
        }
        String secretKey = secretOrNull();
        if (secretKey == null) {
            return new SyncResult(false, "no_secret");
        }
        try {
            ApiResponse response = transport.send("POST",
                    "/v1/users/" + encode(trimmedId) + (banned ? "/ban" : "/unban"),
                    secretKey, null);
            if (isSuccess(response.status())) {
                return new SyncResult(true, "ok");
            }
            LOGGER.log(Level.WARNING, "Clerk ban/unban failed with HTTP status={0} for user={1}",
                    new Object[]{response.status(), trimmedId});
            return new SyncResult(false, "remote_error");
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Clerk ban/unban exception for user=" + trimmedId
                    + ": " + ex.getClass().getSimpleName());
            return new SyncResult(false, "remote_error");
        }
    }

    /** Reads back the Clerk banned flag to prove deactivation took effect. */
    public BanLookup getUserBanned(String clerkUserId) {
        String trimmedId = validIdOrNull(clerkUserId);
        if (trimmedId == null) {
            return new BanLookup(false, false, "invalid_clerk_id");
        }
        String secretKey = secretOrNull();
        if (secretKey == null) {
            return new BanLookup(false, false, "no_secret");
        }
        try {
            ApiResponse response = transport.send("GET",
                    "/v1/users/" + encode(trimmedId), secretKey, null);
            if (response.status() == 404) {
                return new BanLookup(false, false, "not_found");
            }
            if (!isSuccess(response.status()) || response.body() == null) {
                return new BanLookup(false, false, "remote_error");
            }
            JsonNode root = MAPPER.readTree(response.body());
            return new BanLookup(true, root.path("banned").asBoolean(false), "ok");
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Clerk ban read exception: "
                    + ex.getClass().getSimpleName());
            return new BanLookup(false, false, "remote_error");
        }
    }

    /** Deletes a Clerk account. Callers must only pass accounts they own. */
    public SyncResult deleteUser(String clerkUserId) {
        String trimmedId = validIdOrNull(clerkUserId);
        if (trimmedId == null) {
            return new SyncResult(false, "invalid_clerk_id");
        }
        String secretKey = secretOrNull();
        if (secretKey == null) {
            return new SyncResult(false, "no_secret");
        }
        try {
            ApiResponse response = transport.send("DELETE",
                    "/v1/users/" + encode(trimmedId), secretKey, null);
            if (isSuccess(response.status()) || response.status() == 404) {
                return new SyncResult(true, "ok");
            }
            LOGGER.log(Level.WARNING, "Clerk user deletion failed with HTTP status={0}",
                    response.status());
            return new SyncResult(false, "remote_error");
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Clerk user deletion exception: "
                    + ex.getClass().getSimpleName());
            return new SyncResult(false, "remote_error");
        }
    }

    public Optional<String> reconcileRole(String clerkUserId, String localRole) {
        RoleLookup lookup = getUserRole(clerkUserId);
        if (!lookup.found()) {
            return Optional.empty();
        }
        return Optional.ofNullable(lookup.role())
                .filter(remote -> !remote.equals(localRole));
    }

    /** Clerk error code only (e.g. form_identifier_exists); never the raw body. */
    private static String errorCode(String body) {
        if (body == null || body.isBlank()) {
            return "none";
        }
        try {
            JsonNode errors = MAPPER.readTree(body).path("errors");
            if (errors.isArray() && !errors.isEmpty()) {
                String code = errors.get(0).path("code").asText("unknown");
                String param = errors.get(0).path("meta").path("param_name")
                        .asText("");
                String safe = (code + (param.isBlank() ? "" : ":" + param))
                        .replaceAll("[^A-Za-z0-9_.:-]", "");
                return safe;
            } 
        } catch (Exception ignored) {
            // fall through
        }
        return "unknown";
    }

    private static String deriveUsername(String email) {
        String local = email.trim().toLowerCase(java.util.Locale.ROOT);
        int at = local.indexOf('@');
        if (at > 0) {
            local = local.substring(0, at);
        }
        int plus = local.indexOf('+');
        if (plus > 0) {
            local = local.substring(0, plus);
        }
        String username = local.replaceAll("[^a-z0-9_]", "_");
        return username.length() < 4 ? username + "_user" : username;
    }

    private String secretOrNull() {
        String secretKey = config.clerkSecretKey();
        return secretKey == null || secretKey.isBlank() ? null : secretKey;
    }

    private static String validIdOrNull(String clerkUserId) {
        if (clerkUserId == null || clerkUserId.isBlank()) {
            return null;
        }
        String trimmed = clerkUserId.trim();
        return SAFE_CLERK_USER_ID.matcher(trimmed).matches() ? trimmed : null;
    }

    private static boolean isSuccess(int status) {
        return status >= 200 && status < 300;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static final class HttpClerkTransport implements ClerkTransport {
        private final HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        @Override
        public ApiResponse send(String method, String path, String secretKey, String jsonPayload) {
            try {
                URI uri = URI.create("https://api.clerk.com" + path);
                HttpRequest.Builder builder = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(10))
                        .header("Authorization", "Bearer " + secretKey)
                        .header("Content-Type", "application/json");
                if (jsonPayload == null) {
                    builder.method(method, HttpRequest.BodyPublishers.noBody());
                } else {
                    builder.method(method,
                            HttpRequest.BodyPublishers.ofString(jsonPayload, StandardCharsets.UTF_8));
                }
                HttpResponse<String> response = client.send(builder.build(),
                        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                return new ApiResponse(response.statusCode(), response.body());
            } catch (Exception ex) {
                return new ApiResponse(0, null);
            }
        }
    }
}
