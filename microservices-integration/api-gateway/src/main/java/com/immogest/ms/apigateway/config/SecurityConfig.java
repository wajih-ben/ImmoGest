package com.immogest.ms.apigateway.config;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    private static final Set<String> KNOWN_ROLES = Set.of(
        "ADMIN", "GESTIONNAIRE", "AGENT_VISITE", "TECHNICIEN",
        "PROPRIETAIRE", "COMPTABLE", "LOCATAIRE");

    @Value("${IMMOGEST_SCRAPE_TOKEN:}")
    private String scrapeToken;

    @Bean
    public SecurityWebFilterChain springSecurityFilterChain(ServerHttpSecurity http) {
        http
            .csrf(ServerHttpSecurity.CsrfSpec::disable)
            .authorizeExchange(exchanges -> exchanges
                .pathMatchers("/actuator/health", "/actuator/info").permitAll()
                .pathMatchers("/actuator/prometheus").access((authentication, context) ->
                        authentication.map(auth -> prometheusDecision(auth, context.getExchange()))
                                .switchIfEmpty(Mono.fromSupplier(
                                        () -> prometheusDecision(null, context.getExchange()))))
                .anyExchange().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(clerkJwtAuthenticationConverter())));
        return http.build();
    }

    /**
     * Role Clerk (claim top-level "role") vers autorite Spring.
     * S-02 : role absent ou inconnu = aucune autorite, jamais de defaut.
     */
    public Converter<Jwt, Mono<AbstractAuthenticationToken>> clerkJwtAuthenticationConverter() {
        ReactiveJwtAuthenticationConverter converter = new ReactiveJwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String role = jwt.getClaimAsString("role");
            if (role == null || !KNOWN_ROLES.contains(role)) {
                return Flux.empty();
            }
            return Flux.just(new SimpleGrantedAuthority("ROLE_" + role));
        });
        return converter;
    }

    private AuthorizationDecision prometheusDecision(Authentication authentication, ServerWebExchange exchange) {
        boolean admin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        String remote = exchange.getRequest().getRemoteAddress() == null
                ? null : exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
        return new AuthorizationDecision(admin || scrapeAllowed(scrapeToken,
                exchange.getRequest().getHeaders().getFirst("X-Immogest-Scrape-Token"), remote));
    }

    /**
     * Scrape Prometheus interne (0.84) : jeton dedie en en-tete ET source
     * sur le reseau prive Compose. L'hote via port publie arrive par la
     * passerelle du bridge (.1) ou en loopback : refuse, meme avec le jeton.
     * L'acces externe reste le JWT Clerk ADMIN.
     */
    static boolean scrapeAllowed(String expectedToken, String providedToken, String remoteAddress) {
        if (expectedToken == null || expectedToken.isBlank() || providedToken == null) {
            return false;
        }
        boolean tokenOk = MessageDigest.isEqual(
                expectedToken.getBytes(StandardCharsets.UTF_8),
                providedToken.getBytes(StandardCharsets.UTF_8));
        if (!tokenOk || remoteAddress == null) {
            return false;
        }
        try {
            InetAddress address = InetAddress.getByName(remoteAddress);
            byte[] bytes = address.getAddress();
            boolean bridgeGateway = bytes.length == 4 && bytes[3] == 1;
            return address.isSiteLocalAddress() && !address.isLoopbackAddress() && !bridgeGateway;
        } catch (Exception e) {
            return false;
        }
    }
}
