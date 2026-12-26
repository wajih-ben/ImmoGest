package com.immogest.web.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Generates and verifies per-session CSRF tokens using constant-time comparison (S-09).
 */
public final class CsrfTokens {

    public static final String SESSION_ATTR = "immogest.csrf.token";
    public static final String REQUEST_ATTR = "csrfToken";
    public static final String PARAM_NAME = "_csrf";
    public static final String HEADER_NAME = "X-CSRF-Token";

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int TOKEN_BYTES = 32;

    private CsrfTokens() {
    }

    public static String getOrCreate(HttpSession session) {
        Object existing = session.getAttribute(SESSION_ATTR);
        if (existing instanceof String token && !token.isBlank()) {
            return token;
        }
        byte[] bytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(bytes);
        String created = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(SESSION_ATTR, created);
        return created;
    }

    public static void bindToRequest(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        request.setAttribute(REQUEST_ATTR, getOrCreate(session));
    }

    public static boolean isValid(HttpSession session, String candidateToken) {
        if (session == null || candidateToken == null || candidateToken.isBlank()) {
            return false;
        }
        Object expectedObj = session.getAttribute(SESSION_ATTR);
        if (!(expectedObj instanceof String expected) || expected.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                candidateToken.trim().getBytes(StandardCharsets.UTF_8)
        );
    }
}
