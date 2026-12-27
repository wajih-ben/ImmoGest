package com.immogest.web.config;

import java.util.function.Function;

/**
 * Resolves public and server-side configuration from environment variables or system properties.
 * Never exposes private keys (such as CLERK_SECRET_KEY) to JSP views or browser scripts.
 */
public final class WebAppConfig {

    // Public Development instance shared by the team (phase 0). The secret
    // key has no default and must come from the environment.
    static final String DEFAULT_CLERK_PUBLISHABLE_KEY =
            "pk_test_Z2xvd2luZy1sZW11ci03ODg1LmNsZXJrLmFjY291bnRzLmRldiQ";
    static final String DEFAULT_CLERK_ISSUER_URL =
            "https://glowing-lemur-7885.clerk.accounts.dev";

    private final Function<String, String> lookup;

    public WebAppConfig() {
        this(WebAppConfig::defaultLookup);
    }

    public WebAppConfig(Function<String, String> lookup) {
        this.lookup = lookup;
    }

    private static String defaultLookup(String key) {
        String sys = System.getProperty(key);
        if (sys != null && !sys.isBlank()) {
            return sys.trim();
        }
        String env = System.getenv(key);
        return env != null && !env.isBlank() ? env.trim() : null;
    }

    public String clerkPublishableKey() {
        String key = lookup.apply("CLERK_PUBLISHABLE_KEY");
        return key != null ? key : DEFAULT_CLERK_PUBLISHABLE_KEY;
    }

    /**
     * Server-side only secret key for Clerk Backend API calls (F-33 role metadata sync).
     * Never expose to ServletContext, JSP views, or browser scripts.
     */
    public String clerkSecretKey() {
        return lookup.apply("CLERK_SECRET_KEY");
    }

    public String clerkIssuerUrl() {
        String issuer = lookup.apply("CLERK_ISSUER_URL");
        if (issuer == null) {
            return DEFAULT_CLERK_ISSUER_URL;
        }
        return issuer.endsWith("/") ? issuer.substring(0, issuer.length() - 1) : issuer;
    }

    public String clerkJwksUrl() {
        String jwks = lookup.apply("CLERK_JWKS_URL");
        if (jwks != null) {
            return jwks;
        }
        String issuer = clerkIssuerUrl();
        return issuer == null ? null : issuer + "/.well-known/jwks.json";
    }

    /**
     * S-13 : profil HTTPS local active explicitement
     * (docker-compose.https.yml). Faux par defaut pour ne pas casser la
     * demonstration HTTP locale : cookie Secure et HSTS ne sont alors
     * poses que sur les requetes reellement HTTPS.
     */
    public boolean httpsEnabled() {
        String value = lookup.apply("IMMOGEST_HTTPS_ENABLED");
        return value != null && ("true".equalsIgnoreCase(value)
                || "1".equals(value) || "yes".equalsIgnoreCase(value));
    }

    public boolean isClerkConfigured() {
        return clerkPublishableKey() != null;
    }

    public String clerkFrontendApiOrigin() {
        String issuer = clerkIssuerUrl();
        if (issuer == null || !issuer.startsWith("https://")) {
            return null;
        }
        int slashAfterHost = issuer.indexOf('/', "https://".length());
        return slashAfterHost > 0 ? issuer.substring(0, slashAfterHost) : issuer;
    }
}
