package com.immogest.web.websocket;

import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.ClerkJwtVerifier;
import com.immogest.web.security.CurrentUserView;
import jakarta.websocket.HandshakeResponse;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpointConfig;

import java.net.HttpCookie;
import java.util.List;
import java.util.Optional;

/**
 * Authenticates WebSocket handshakes using the Clerk JWT (__session cookie or Bearer header)
 * so no anonymous WebSocket connection is ever accepted.
 */
public class AuthenticatedWsConfigurator extends ServerEndpointConfig.Configurator {

    public static final String USER_PROP = "immogest.ws.currentUser";

    private final ClerkJwtVerifier verifier;

    public AuthenticatedWsConfigurator() {
        this(new ClerkJwtVerifier());
    }

    public AuthenticatedWsConfigurator(ClerkJwtVerifier verifier) {
        this.verifier = verifier;
    }

    @Override
    public void modifyHandshake(ServerEndpointConfig sec, HandshakeRequest request, HandshakeResponse response) {
        String token = extractJwt(request);
        if (token == null) {
            sec.getUserProperties().put(USER_PROP, CurrentUserView.anonymous());
            return;
        }
        Optional<ClerkJwtVerifier.VerifiedToken> verified = verifier.verify(token);
        if (verified.isEmpty()) {
            sec.getUserProperties().put(USER_PROP, CurrentUserView.anonymous());
            return;
        }
        ClerkJwtVerifier.VerifiedToken u = verified.get();
        sec.getUserProperties().put(USER_PROP,
                new CurrentUserView(true, u.subject(), u.role(), u.displayName(), u.email()));
    }

    static String extractJwt(HandshakeRequest request) {
        List<String> authHeaders = request.getHeaders().get("Authorization");
        if (authHeaders != null) {
            for (String h : authHeaders) {
                if (h != null && h.regionMatches(true, 0, "Bearer ", 0, 7)) {
                    String candidate = h.substring(7).trim();
                    if (!candidate.isEmpty()) {
                        return candidate;
                    }
                }
            }
        }
        List<String> cookieHeaders = request.getHeaders().get("Cookie");
        if (cookieHeaders != null) {
            for (String header : cookieHeaders) {
                for (String rawPair : header.split(";")) {
                    try {
                        for (HttpCookie cookie : HttpCookie.parse(rawPair.trim())) {
                            if (ClerkJwtAuthenticationMechanism.CLERK_SESSION_COOKIE.equals(cookie.getName())
                                    && cookie.getValue() != null && !cookie.getValue().isBlank()) {
                                return cookie.getValue().trim();
                            }
                        }
                    } catch (IllegalArgumentException ignored) {
                        // Ignore malformed cookie segment.
                    }
                }
            }
        }
        return null;
    }
}
