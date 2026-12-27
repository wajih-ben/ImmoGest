package com.immogest.web.admin;

import com.immogest.web.security.Role;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 0.76 real-API proof, opt-in only: runs solely when IMMOGEST_CLERK_IT is
 * set (create, then cleanup) and CLERK_SECRET_KEY is in the environment.
 * Creates ONE clearly disposable +clerk_test account with a generated
 * password that is never printed or stored, verifies its role metadata,
 * changes the role, and records only the Clerk id in target/ so the local
 * utilisateur row can be inserted and removed between the two phases.
 * Cleanup deletes that same disposable account and verifies it is gone.
 */
class ClerkSyncDisposableTest {

    private static final Path ID_FILE = Path.of("target", "clerk-it-disposable-id.txt");

    @Test
    void disposableAccountLifecycle() throws Exception {
        String mode = System.getenv("IMMOGEST_CLERK_IT");
        Assumptions.assumeTrue("create".equals(mode) || "cleanup".equals(mode),
                "opt-in integration proof only");
        Assumptions.assumeTrue(System.getenv("CLERK_SECRET_KEY") != null
                && !System.getenv("CLERK_SECRET_KEY").isBlank(), "secret key in env");
        ClerkAdminClient client = new ClerkAdminClient();

        if ("create".equals(mode)) {
            String email = "e4-sync-" + Instant.now().getEpochSecond()
                    + "+clerk_test@example.com";
            String password = generatePassword();
            ClerkAdminClient.CreatedUser created = client.createUser(
                    email, "E4", "SyncTest", password, Role.LOCATAIRE);
            assertTrue(created.created(), "creation status=" + created.statusCode());
            ClerkAdminClient.RoleLookup lookup = client.getUserRole(created.clerkId());
            assertTrue(lookup.found());
            assertEquals(Role.LOCATAIRE, lookup.role());
            assertTrue(client.syncUserRole(created.clerkId(), Role.TECHNICIEN).synced());
            assertEquals(Role.TECHNICIEN, client.getUserRole(created.clerkId()).role());
            // 0.77: ban cuts sign-in/sessions on Clerk, unban restores it.
            assertTrue(client.setUserBanned(created.clerkId(), true).synced());
            assertTrue(client.getUserBanned(created.clerkId()).banned());
            assertTrue(client.setUserBanned(created.clerkId(), false).synced());
            assertEquals(false, client.getUserBanned(created.clerkId()).banned());
            Files.createDirectories(ID_FILE.getParent());
            Files.writeString(ID_FILE, created.clerkId());
            System.out.println("CLERK-IT create ok, role LOCATAIRE -> TECHNICIEN verified");
        } else {
            String clerkId = Files.readString(ID_FILE).trim();
            assertTrue(client.deleteUser(clerkId).synced());
            ClerkAdminClient.RoleLookup lookup = client.getUserRole(clerkId);
            assertEquals("not_found", lookup.statusCode());
            Files.deleteIfExists(ID_FILE);
            System.out.println("CLERK-IT cleanup ok, disposable account gone");
        }
    }

    private static String generatePassword() {
        String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789!@#%";
        SecureRandom random = new SecureRandom();
        StringBuilder sb = new StringBuilder("E4-sync-");
        for (int i = 0; i < 24; i++) {
            sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return sb.toString();
    }
}
