package com.immogest.web;

import com.immogest.web.config.WebAppConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WebAppConfigTest {

    @Test
    void clerkDefaultsUseSharedDevelopmentInstance() {
        WebAppConfig config = new WebAppConfig(key -> null);

        assertEquals("pk_test_Z2xvd2luZy1sZW11ci03ODg1LmNsZXJrLmFjY291bnRzLmRldiQ",
                config.clerkPublishableKey());
        assertEquals("https://glowing-lemur-7885.clerk.accounts.dev",
                config.clerkIssuerUrl());
        assertEquals("https://glowing-lemur-7885.clerk.accounts.dev/.well-known/jwks.json",
                config.clerkJwksUrl());
        assertEquals("https://glowing-lemur-7885.clerk.accounts.dev",
                config.clerkFrontendApiOrigin());
        assertNull(config.clerkSecretKey());
    }

    @Test
    void environmentOverridesClerkDefaults() {
        WebAppConfig config = new WebAppConfig(Map.of(
                "CLERK_PUBLISHABLE_KEY", "pk_test_custom",
                "CLERK_ISSUER_URL", "https://custom.clerk.accounts.dev/"
        )::get);

        assertEquals("pk_test_custom", config.clerkPublishableKey());
        assertEquals("https://custom.clerk.accounts.dev", config.clerkIssuerUrl());
    }

    @Test
    void dotEnvLookupPrioritizesEnvLocalAndFiltersPlaceholder(@TempDir Path tempDir) throws Exception {
        Path envBase = tempDir.resolve(".env");
        Path envLocal = tempDir.resolve(".env.local");
        Files.writeString(envBase, "OPENAI_API_KEY=sk-proj-CHANGE_ME\n", StandardCharsets.UTF_8);
        Files.writeString(envLocal, "# comment\nOPENAI_API_KEY=\"sk-local-demo-key\"\n", StandardCharsets.UTF_8);

        String resolved = WebAppConfig.lookupDotEnv("OPENAI_API_KEY", List.of(envLocal, envBase));
        assertEquals("sk-local-demo-key", resolved);

        WebAppConfig placeholderCfg = new WebAppConfig(Map.of("OPENAI_API_KEY", "sk-proj-CHANGE_ME")::get);
        assertFalse(placeholderCfg.isOpenAiConfigured());
        assertNull(placeholderCfg.openAiApiKey());

        WebAppConfig validCfg = new WebAppConfig(Map.of("OPENAI_API_KEY", resolved)::get);
        assertTrue(validCfg.isOpenAiConfigured());
        assertEquals("sk-local-demo-key", validCfg.openAiApiKey());
    }
}
