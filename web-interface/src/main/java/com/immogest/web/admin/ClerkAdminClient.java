package com.immogest.web.admin;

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
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Server-side client for synchronizing user roles to Clerk public_metadata (F-33).
 * Uses CLERK_SECRET_KEY strictly on the server and never logs secret values.
 */
public class ClerkAdminClient {

    public record SyncResult(boolean synced, String statusCode) {
    }

    @FunctionalInterface
    public interface MetadataPatchTransport {
        int patch(String clerkUserId, String secretKey, String jsonPayload);
    }

    private static final Logger LOGGER = Logger.getLogger(ClerkAdminClient.class.getName());
    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final Pattern SAFE_CLERK_USER_ID = Pattern.compile("^[A-Za-z0-9_.-]{3,100}$");

    private final WebAppConfig config;
    private final MetadataPatchTransport transport;

    public ClerkAdminClient() {
        this(new WebAppConfig(), new HttpMetadataPatchTransport());
    }

    public ClerkAdminClient(WebAppConfig config, MetadataPatchTransport transport) {
        this.config = config;
        this.transport = transport;
    }

    public SyncResult syncUserRole(String clerkUserId, String role) {
        if (role == null || !Role.ALL.contains(role)) {
            throw new IllegalArgumentException("Unsupported role for Clerk metadata sync");
        }
        if (clerkUserId == null || clerkUserId.isBlank()) {
            return new SyncResult(false, "no_clerk_id");
        }
        String trimmedId = clerkUserId.trim();
        if (!SAFE_CLERK_USER_ID.matcher(trimmedId).matches()) {
            return new SyncResult(false, "invalid_clerk_id");
        }
        String secretKey = config.clerkSecretKey();
        if (secretKey == null || secretKey.isBlank()) {
            return new SyncResult(false, "no_secret");
        }

        try {
            String payload = MAPPER.writeValueAsString(Map.of(
                    "public_metadata", Map.of("role", role)
            ));
            int status = transport.patch(trimmedId, secretKey, payload);
            if (status >= 200 && status < 300) {
                return new SyncResult(true, "ok");
            }
            LOGGER.log(Level.WARNING, "Clerk metadata sync failed with HTTP status={0} for user={1}",
                    new Object[]{status, trimmedId});
            return new SyncResult(false, "remote_error");
        } catch (Exception ex) {
            LOGGER.log(Level.WARNING, "Clerk metadata sync exception for user=" + trimmedId + ": " + ex.getClass().getSimpleName());
            return new SyncResult(false, "remote_error");
        }
    }

    private static final class HttpMetadataPatchTransport implements MetadataPatchTransport {
        private final HttpClient client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        @Override
        public int patch(String clerkUserId, String secretKey, String jsonPayload) {
            try {
                String encodedId = URLEncoder.encode(clerkUserId, StandardCharsets.UTF_8);
                URI uri = URI.create("https://api.clerk.com/v1/users/" + encodedId + "/metadata");
                HttpRequest request = HttpRequest.newBuilder(uri)
                        .timeout(Duration.ofSeconds(8))
                        .header("Authorization", "Bearer " + secretKey)
                        .header("Content-Type", "application/json")
                        .method("PATCH", HttpRequest.BodyPublishers.ofString(jsonPayload, StandardCharsets.UTF_8))
                        .build();
                return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            } catch (Exception ex) {
                return 0;
            }
        }
    }
}
