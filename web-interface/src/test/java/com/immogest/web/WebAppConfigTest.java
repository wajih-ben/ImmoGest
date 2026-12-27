package com.immogest.web;

import com.immogest.web.config.WebAppConfig;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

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
}
