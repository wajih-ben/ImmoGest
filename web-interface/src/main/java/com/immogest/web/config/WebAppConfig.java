package com.immogest.web.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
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
    static final String DEFAULT_OPENAI_BASE_URL = "https://api.openai.com/v1";
    static final String DEFAULT_OPENAI_MODEL = "gpt-4o-mini";
    static final String DEFAULT_NVIDIA_BASE_URL = "https://integrate.api.nvidia.com/v1";
    static final String DEFAULT_NVIDIA_MODEL = "nvidia/nemotron-3.5-lightning-30b-a3b";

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
        if (env != null && !env.isBlank()) {
            return env.trim();
        }
        return lookupDotEnv(key, List.of(
                Path.of(".env.local"),
                Path.of(".env"),
                Path.of("..", ".env.local"),
                Path.of("..", ".env")
        ));
    }

    public static String lookupDotEnv(String key, List<Path> candidateFiles) {
        if (key == null || key.isBlank() || candidateFiles == null) {
            return null;
        }
        for (Path path : candidateFiles) {
            if (path == null || !Files.isRegularFile(path)) {
                continue;
            }
            try {
                for (String rawLine : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                    String line = rawLine.trim();
                    if (!line.isEmpty() && line.charAt(0) == '\uFEFF') {
                        line = line.substring(1).trim();
                    }
                    if (line.isEmpty() || line.startsWith("#") || !line.contains("=")) {
                        continue;
                    }
                    int eq = line.indexOf('=');
                    String k = line.substring(0, eq).trim();
                    if (!key.equals(k)) {
                        continue;
                    }
                    String v = line.substring(eq + 1).trim();
                    if ((v.startsWith("\"") && v.endsWith("\"") && v.length() >= 2)
                            || (v.startsWith("'") && v.endsWith("'") && v.length() >= 2)) {
                        v = v.substring(1, v.length() - 1).trim();
                    }
                    if (!v.isBlank()) {
                        return v;
                    }
                }
            } catch (IOException ignored) {
                // Ignore unreadable env files and continue fallback chain
            }
        }
        return null;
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

    /**
     * Server-side only OpenAI API key for optional AI features.
     * Never expose to ServletContext, JSP views, or browser scripts.
     */
    public String openAiApiKey() {
        String key = lookup.apply("OPENAI_API_KEY");
        if (key == null || key.isBlank() || key.contains("CHANGE_ME")) {
            return null;
        }
        return key;
    }

    public boolean isOpenAiConfigured() {
        return openAiApiKey() != null;
    }

    public String openAiBaseUrl() {
        String url = lookup.apply("OPENAI_BASE_URL");
        if (url == null) {
            return DEFAULT_OPENAI_BASE_URL;
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public String openAiModel() {
        String model = lookup.apply("OPENAI_MODEL");
        return model != null ? model : DEFAULT_OPENAI_MODEL;
    }

    /**
     * Server-side only NVIDIA NIM API key for automatic AI failover when OpenAI is unavailable.
     * Never expose to ServletContext, JSP views, or browser scripts.
     */
    public String nvidiaApiKey() {
        String key = lookup.apply("NVIDIA_API_KEY");
        if (key == null || key.isBlank() || key.contains("CHANGE_ME")) {
            return null;
        }
        return key;
    }

    public boolean isNvidiaConfigured() {
        return nvidiaApiKey() != null;
    }

    public String nvidiaBaseUrl() {
        String url = lookup.apply("NVIDIA_BASE_URL");
        if (url == null) {
            return DEFAULT_NVIDIA_BASE_URL;
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    public String nvidiaModel() {
        String model = lookup.apply("NVIDIA_MODEL");
        return model != null ? model : DEFAULT_NVIDIA_MODEL;
    }
}
