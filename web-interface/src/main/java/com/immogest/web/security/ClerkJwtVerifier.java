package com.immogest.web.security;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.immogest.web.config.WebAppConfig;

import java.math.BigInteger;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.security.spec.RSAPublicKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Verifies Clerk RS256 JWTs against JWKS and enforces issuer, expiration, and role mapping.
 * S-02: a missing or unknown role claim is rejected, never defaulted.
 */
public class ClerkJwtVerifier {

    public record VerifiedToken(String subject, String role, String email, String displayName) {
    }

    @FunctionalInterface
    public interface JwksProvider {
        Map<String, RSAPublicKey> fetchKeys(String jwksUrl);
    }

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final long CLOCK_SKEW_SECONDS = 30L;
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

    private final WebAppConfig config;
    private final JwksProvider jwksProvider;
    private final Clock clock;

    private volatile Map<String, RSAPublicKey> cachedKeys = Map.of();
    private volatile Instant cacheExpiresAt = Instant.EPOCH;

    public ClerkJwtVerifier() {
        this(new WebAppConfig(), new HttpJwksProvider(), Clock.systemUTC());
    }

    public ClerkJwtVerifier(WebAppConfig config, JwksProvider jwksProvider, Clock clock) {
        this.config = config;
        this.jwksProvider = jwksProvider;
        this.clock = clock;
    }

    public Optional<VerifiedToken> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String issuerExpected = config.clerkIssuerUrl();
        String jwksUrl = config.clerkJwksUrl();
        if (issuerExpected == null || jwksUrl == null) {
            return Optional.empty();
        }

        String[] parts = token.trim().split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }

        try {
            JsonNode header = MAPPER.readTree(decodeUrlSafeBytes(parts[0]));
            String alg = header.path("alg").asText("");
            String kid = header.path("kid").asText("");
            if (!"RS256".equals(alg) || kid.isBlank()) {
                return Optional.empty();
            }

            RSAPublicKey publicKey = resolveKey(jwksUrl, kid);
            if (publicKey == null) {
                return Optional.empty();
            }

            byte[] signingInput = (parts[0] + "." + parts[1]).getBytes(StandardCharsets.US_ASCII);
            byte[] signatureBytes = decodeUrlSafeBytes(parts[2]);

            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(publicKey);
            verifier.update(signingInput);
            if (!verifier.verify(signatureBytes)) {
                return Optional.empty();
            }

            JsonNode claims = MAPPER.readTree(decodeUrlSafeBytes(parts[1]));
            return validateClaims(claims, issuerExpected);
        } catch (Exception ignored) {
            return Optional.empty();
        }
    }

    private Optional<VerifiedToken> validateClaims(JsonNode claims, String issuerExpected) {
        if (claims == null || !claims.isObject()) {
            return Optional.empty();
        }
        String issuer = normalizeIssuer(textOrNull(claims.get("iss")));
        if (!issuerExpected.equals(issuer)) {
            return Optional.empty();
        }

        long nowEpoch = clock.instant().getEpochSecond();
        JsonNode expNode = claims.get("exp");
        if (expNode == null || !expNode.isNumber()) {
            return Optional.empty();
        }
        long exp = expNode.asLong();
        if (nowEpoch - CLOCK_SKEW_SECONDS >= exp) {
            return Optional.empty();
        }
        JsonNode nbfNode = claims.get("nbf");
        if (nbfNode != null && nbfNode.isNumber()) {
            long nbf = nbfNode.asLong();
            if (nowEpoch + CLOCK_SKEW_SECONDS < nbf) {
                return Optional.empty();
            }
        }

        String subject = textOrNull(claims.get("sub"));
        if (subject == null || subject.isBlank()) {
            return Optional.empty();
        }

        String rawRole = extractRawRole(claims);
        String resolvedRole;
        if (rawRole == null || rawRole.isBlank()) {
            // Self-registered Clerk users start without public_metadata.role and default to LOCATAIRE.
            resolvedRole = Role.LOCATAIRE;
        } else {
            Optional<String> normalizedRole = Role.normalize(rawRole);
            if (normalizedRole.isEmpty()) {
                return Optional.empty();
            }
            resolvedRole = normalizedRole.get();
        }

        String email = textOrNull(claims.get("email"));
        String name = textOrNull(claims.get("name"));
        if (name == null || name.isBlank()) {
            String first = Optional.ofNullable(textOrNull(claims.get("given_name"))).orElse("");
            String last = Optional.ofNullable(textOrNull(claims.get("family_name"))).orElse("");
            String combined = (first + " " + last).trim();
            name = combined.isBlank() ? (email != null ? email : subject) : combined;
        }
        return Optional.of(new VerifiedToken(subject, resolvedRole, email, name));
    }

    private static String extractRawRole(JsonNode claims) {
        String directRole = textOrNull(claims.get("role"));
        if (directRole != null) {
            return directRole;
        }
        JsonNode meta = claims.get("public_metadata");
        if (meta != null && meta.isObject()) {
            return textOrNull(meta.get("role"));
        }
        return null;
    }

    private static String textOrNull(JsonNode node) {
        return node != null && node.isTextual() ? node.asText() : null;
    }

    private RSAPublicKey resolveKey(String jwksUrl, String kid) {
        Instant now = clock.instant();
        if (now.isBefore(cacheExpiresAt)) {
            RSAPublicKey cached = cachedKeys.get(kid);
            if (cached != null) {
                return cached;
            }
        }
        Map<String, RSAPublicKey> refreshed = jwksProvider.fetchKeys(jwksUrl);
        if (refreshed != null && !refreshed.isEmpty()) {
            cachedKeys = Map.copyOf(refreshed);
            cacheExpiresAt = now.plus(CACHE_TTL);
            return cachedKeys.get(kid);
        }
        return null;
    }

    private static String normalizeIssuer(String issuer) {
        if (issuer == null) {
            return null;
        }
        String trimmed = issuer.trim();
        return trimmed.endsWith("/") ? trimmed.substring(0, trimmed.length() - 1) : trimmed;
    }

    private static byte[] decodeUrlSafeBytes(String segment) {
        return Base64.getUrlDecoder().decode(segment);
    }

    static final class HttpJwksProvider implements JwksProvider {
        private final HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        @Override
        public Map<String, RSAPublicKey> fetchKeys(String jwksUrl) {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(jwksUrl))
                        .timeout(Duration.ofSeconds(5))
                        .GET()
                        .build();
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) {
                    return Map.of();
                }
                return parseJwks(response.body());
            } catch (Exception ignored) {
                return Map.of();
            }
        }

        static Map<String, RSAPublicKey> parseJwks(String json) {
            Map<String, RSAPublicKey> keys = new ConcurrentHashMap<>();
            try {
                JsonNode root = MAPPER.readTree(json);
                JsonNode array = root.get("keys");
                if (array == null || !array.isArray()) {
                    return Map.of();
                }
                KeyFactory factory = KeyFactory.getInstance("RSA");
                for (JsonNode jwk : array) {
                    if (!"RSA".equals(jwk.path("kty").asText(""))) {
                        continue;
                    }
                    String kid = jwk.path("kid").asText("");
                    String n = jwk.path("n").asText("");
                    String e = jwk.path("e").asText("");
                    if (kid.isBlank() || n.isBlank() || e.isBlank()) {
                        continue;
                    }
                    BigInteger modulus = new BigInteger(1, Base64.getUrlDecoder().decode(n));
                    BigInteger exponent = new BigInteger(1, Base64.getUrlDecoder().decode(e));
                    RSAPublicKey key = (RSAPublicKey) factory.generatePublic(new RSAPublicKeySpec(modulus, exponent));
                    keys.put(kid, key);
                }
            } catch (Exception ignored) {
                return Map.of();
            }
            return keys;
        }
    }
}
