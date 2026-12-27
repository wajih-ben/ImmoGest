package com.immogest.ms.apigateway.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;

class SecurityConfigTest {

    private Jwt jwtWithRole(String role) {
        Jwt.Builder builder = Jwt.withTokenValue("tok")
            .header("alg", "RS256")
            .claim("sub", "user_test")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300));
        if (role != null) {
            builder.claim("role", role);
        }
        return builder.build();
    }

    @Test
    void adminRoleIsExtracted() {
        AbstractAuthenticationToken auth = new SecurityConfig()
            .clerkJwtAuthenticationConverter().convert(jwtWithRole("ADMIN")).block();
        assertEquals("ROLE_ADMIN", auth.getAuthorities().iterator().next().getAuthority());
    }

    @Test
    void absentOrUnknownRoleGrantsNothing() {
        SecurityConfig config = new SecurityConfig();
        AbstractAuthenticationToken noRole = config
            .clerkJwtAuthenticationConverter().convert(jwtWithRole(null)).block();
        assertTrue(noRole.getAuthorities().isEmpty(), "S-02 : aucun role par defaut");

        AbstractAuthenticationToken unknown = config
            .clerkJwtAuthenticationConverter().convert(jwtWithRole("SUPERADMIN")).block();
        assertTrue(unknown.getAuthorities().isEmpty(), "S-02 : role inconnu refuse");
    }
}
