package com.immogest.web.admin;

import com.immogest.web.admin.ClerkAdminClient.ApiResponse;
import com.immogest.web.config.WebAppConfig;
import com.immogest.web.security.Role;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 0.76: Clerk backend client against a mocked transport, no network. */
class ClerkAdminClientTest {

    private record Call(String method, String path, String payload) {
    }

    @Test
    void createReadSyncDeleteFlow() {
        List<Call> calls = new ArrayList<>();
        WebAppConfig config = new WebAppConfig(Map.of("CLERK_SECRET_KEY", "sk_test_fake")::get);
        ClerkAdminClient client = new ClerkAdminClient(config, (method, path, secret, payload) -> {
            calls.add(new Call(method, path, payload));
            assertEquals("sk_test_fake", secret);
            return switch (method + " " + path) {
                case "POST /v1/users" -> new ApiResponse(200,
                        "{\"id\":\"user_disposable1\",\"public_metadata\":{\"role\":\"LOCATAIRE\"}}");
                case "GET /v1/users/user_disposable1" -> new ApiResponse(200,
                        "{\"id\":\"user_disposable1\",\"public_metadata\":{\"role\":\"LOCATAIRE\"}}");
                case "PATCH /v1/users/user_disposable1/metadata" -> new ApiResponse(200, "{}");
                case "DELETE /v1/users/user_disposable1" -> new ApiResponse(200, "{}");
                default -> new ApiResponse(500, null);
            };
        });

        ClerkAdminClient.CreatedUser created = client.createUser(
                "disposable+clerk_test@example.com", "Test", "Jetable",
                "a-very-long-test-password-123", Role.LOCATAIRE);
        assertTrue(created.created());
        assertEquals("user_disposable1", created.clerkId());
        assertTrue(calls.get(0).payload().contains("\"LOCATAIRE\""));

        ClerkAdminClient.RoleLookup lookup = client.getUserRole("user_disposable1");
        assertTrue(lookup.found());
        assertEquals(Role.LOCATAIRE, lookup.role());
        assertTrue(client.reconcileRole("user_disposable1", Role.GESTIONNAIRE).isPresent());
        assertTrue(client.reconcileRole("user_disposable1", Role.LOCATAIRE).isEmpty());

        assertTrue(client.syncUserRole("user_disposable1", Role.GESTIONNAIRE).synced());
        assertTrue(client.deleteUser("user_disposable1").synced());
        assertEquals(6, calls.size());
    }

    @Test
    void banUnbanFlow() {
        List<Call> calls = new ArrayList<>();
        WebAppConfig config = new WebAppConfig(Map.of("CLERK_SECRET_KEY", "sk_test_fake")::get);
        ClerkAdminClient client = new ClerkAdminClient(config, (method, path, secret, payload) -> {
            calls.add(new Call(method, path, payload));
            return switch (method + " " + path) {
                case "POST /v1/users/user_disposable1/ban" -> new ApiResponse(200,
                        "{\"id\":\"user_disposable1\",\"banned\":true}");
                case "POST /v1/users/user_disposable1/unban" -> new ApiResponse(200,
                        "{\"id\":\"user_disposable1\",\"banned\":false}");
                case "GET /v1/users/user_disposable1" -> new ApiResponse(200,
                        "{\"id\":\"user_disposable1\",\"banned\":true}");
                default -> new ApiResponse(500, null);
            };
        });

        assertTrue(client.setUserBanned("user_disposable1", true).synced());
        ClerkAdminClient.BanLookup lookup = client.getUserBanned("user_disposable1");
        assertTrue(lookup.found());
        assertTrue(lookup.banned());
        assertTrue(client.setUserBanned("user_disposable1", false).synced());
        assertEquals("no_clerk_id", client.setUserBanned(null, true).statusCode());
        assertEquals(3, calls.size());
    }

    @Test
    void failuresAreReportedWithoutThrowing() {
        WebAppConfig noSecret = new WebAppConfig(Map.<String, String>of()::get);
        ClerkAdminClient client = new ClerkAdminClient(noSecret,
                (method, path, secret, payload) -> new ApiResponse(200, "{}"));
        assertEquals("no_secret", client.createUser("a@b.ma", "A", "B",
                "a-very-long-test-password-123", Role.ADMIN).statusCode());
        assertEquals("no_secret", client.getUserRole("user_x1").statusCode());
        assertFalse(client.deleteUser("user_x1").synced());

        WebAppConfig config = new WebAppConfig(Map.of("CLERK_SECRET_KEY", "sk_test_fake")::get);
        ClerkAdminClient failing = new ClerkAdminClient(config,
                (method, path, secret, payload) -> new ApiResponse(422, "{}"));
        assertFalse(failing.createUser("a@b.ma", "A", "B",
                "a-very-long-test-password-123", Role.ADMIN).created());
        assertThrows(IllegalArgumentException.class, () -> failing.createUser(
                "a@b.ma", "A", "B", "short", Role.ADMIN));
        assertThrows(IllegalArgumentException.class, () -> failing.createUser(
                "a@b.ma", "A", "B", "a-very-long-test-password-123", "SUPERUSER"));
        assertEquals("invalid_clerk_id", failing.getUserRole("../etc").statusCode());
    }

    @Test
    void preservesSafeClerkValidationCodeForTheAdminForm() {
        WebAppConfig config = new WebAppConfig(Map.of("CLERK_SECRET_KEY", "sk_test_fake")::get);
        ClerkAdminClient client = new ClerkAdminClient(config,
                (method, path, secret, payload) -> new ApiResponse(422, """
                        {"errors":[{"code":"form_password_length_too_short","meta":{"param_name":"password"}}]}
                        """));

        ClerkAdminClient.CreatedUser result = client.createUser("a@b.ma", "A", "B",
                "long-enough-for-local-validation", Role.LOCATAIRE);

        assertFalse(result.created());
        assertEquals("form_password_length_too_short:password", result.statusCode());
    }
}
