package com.immogest.ms.maintenanceservice.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.function.Predicate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * S-04 : authentification service-a-service (equivalent interne du flux
 * client_credentials, Clerk ne fournissant pas de client machine dans
 * l'application de developpement actuelle).
 *
 * Un jeton technique dedie, lu depuis l'environnement
 * (IMMOGEST_SERVICE_TOKEN, jamais code en dur ni commite), est accepte
 * uniquement sur les endpoints internes explicitement autorises par le
 * predicat fourni par SecurityConfig. Il donne le role technique distinct
 * ROLE_SERVICE, qui n'est aucun des sept roles metier. Un jeton present
 * mais faux, ou presente sur un autre endpoint, est refuse en 401.
 * Sans cet en-tete, la chaine continue normalement : la propagation du
 * JWT utilisateur reste le chemin habituel.
 */
public class ServiceTokenAuthenticationFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Immogest-Service-Token";
    public static final String SERVICE_PRINCIPAL = "immogest-service";
    public static final String SERVICE_AUTHORITY = "ROLE_SERVICE";

    private final String expectedToken;
    private final Predicate<HttpServletRequest> allowedEndpoint;

    public ServiceTokenAuthenticationFilter(String expectedToken,
                                            Predicate<HttpServletRequest> allowedEndpoint) {
        this.expectedToken = expectedToken == null ? "" : expectedToken.trim();
        this.allowedEndpoint = allowedEndpoint;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String provided = request.getHeader(HEADER);
        if (provided == null) {
            chain.doFilter(request, response);
            return;
        }
        if (!tokenMatches(provided) || !allowedEndpoint.test(request)) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }
        var authentication = new UsernamePasswordAuthenticationToken(
                SERVICE_PRINCIPAL, null,
                List.of(new SimpleGrantedAuthority(SERVICE_AUTHORITY)));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        chain.doFilter(request, response);
    }

    private boolean tokenMatches(String provided) {
        if (expectedToken.isBlank() || provided.isBlank()) {
            return false;
        }
        return MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8),
                provided.trim().getBytes(StandardCharsets.UTF_8));
    }
}
