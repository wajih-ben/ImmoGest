package com.immogest.ms.rentservice.config;

import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenAuthenticationFilter;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    // Rôle absent, vide ou hors de ces 7 rôles : aucune autorité, accès refusé (403).
    private static final Set<String> ROLES_AUTORISES = Set.of(
            "ADMIN", "GESTIONNAIRE", "AGENT_VISITE", "TECHNICIEN",
            "PROPRIETAIRE", "COMPTABLE", "LOCATAIRE");

    @Value("${IMMOGEST_SCRAPE_TOKEN:}")
    private String scrapeToken;

    // S-04 : jeton technique service-a-service, environnement uniquement.
    @Value("${IMMOGEST_SERVICE_TOKEN:}")
    private String serviceToken;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(AbstractHttpConfigurer::disable)
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                .requestMatchers("/actuator/prometheus").access((authentication, context) ->
                        new AuthorizationDecision(isAdmin(authentication.get())
                                || scrapeAllowed(scrapeToken,
                                        context.getRequest().getHeader("X-Immogest-Scrape-Token"),
                                        context.getRequest().getRemoteAddr())))
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").hasRole("ADMIN")
                .anyRequest().authenticated()
            )
            .oauth2ResourceServer(oauth2 -> oauth2
                .jwt(jwt -> jwt.jwtAuthenticationConverter(clerkJwtAuthenticationConverter()))
            )
            // S-04 : ROLE_SERVICE uniquement sur la creation d'echeancier
            // appelee par le coeur (LeaseIntegrationClient) a l'activation.
            .addFilterBefore(new ServiceTokenAuthenticationFilter(serviceToken,
                    request -> "POST".equals(request.getMethod())
                            && "/api/v1/rents/schedules".equals(request.getRequestURI())),
                    BearerTokenAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public Converter<Jwt, AbstractAuthenticationToken> clerkJwtAuthenticationConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            String role = jwt.getClaimAsString("role");
            if (role == null || role.isBlank()) {
                return List.of();
            }
            String effectiveRole = role.trim().toUpperCase();
            if (!ROLES_AUTORISES.contains(effectiveRole)) {
                return List.of();
            }
            return List.of(new SimpleGrantedAuthority("ROLE_" + effectiveRole));
        });
        return converter;
    }

    private boolean isAdmin(Authentication authentication) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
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
