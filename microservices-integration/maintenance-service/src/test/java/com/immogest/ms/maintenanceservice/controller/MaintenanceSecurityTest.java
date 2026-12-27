package com.immogest.ms.maintenanceservice.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.immogest.ms.maintenanceservice.config.SecurityConfig;
import com.immogest.ms.maintenanceservice.dto.PrestataireDto;
import com.immogest.ms.maintenanceservice.service.PrestataireService;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(PrestataireController.class)
@Import(SecurityConfig.class)
class MaintenanceSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SecurityConfig securityConfig;

    @MockBean
    private PrestataireService prestataireService;

    private static final String VALID_BODY = """
        {"nom":"Plomberie Sud","specialite":"PLOMBERIE","email":"sud@plomb.ma","telephone":"0600000000"}
        """;

    @Test
    void clerkJwtConverter_shouldExtractRoleAndGrantNothingWithoutKnownRole() {
        Jwt adminJwt = Jwt.withTokenValue("tok1")
            .header("alg", "RS256")
            .claim("sub", "user_3Nun123")
            .claim("role", "GESTIONNAIRE")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300))
            .build();
        AbstractAuthenticationToken auth1 = securityConfig.clerkJwtAuthenticationConverter().convert(adminJwt);
        assertEquals("ROLE_GESTIONNAIRE", auth1.getAuthorities().iterator().next().getAuthority());

        Jwt noRoleJwt = Jwt.withTokenValue("tok2")
            .header("alg", "RS256")
            .claim("sub", "user_new")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300))
            .build();
        AbstractAuthenticationToken auth2 = securityConfig.clerkJwtAuthenticationConverter().convert(noRoleJwt);
        assertTrue(auth2.getAuthorities().isEmpty(), "S-02 : aucun role par defaut");

        Jwt unknownRoleJwt = Jwt.withTokenValue("tok3")
            .header("alg", "RS256")
            .claim("sub", "user_unknown")
            .claim("role", "SUPERADMIN")
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300))
            .build();
        AbstractAuthenticationToken auth3 = securityConfig.clerkJwtAuthenticationConverter().convert(unknownRoleJwt);
        assertTrue(auth3.getAuthorities().isEmpty(), "S-02 : role inconnu refuse");
    }

    @Test
    void unauthenticatedRequest_shouldReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/maintenance/prestataires"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    void sensitiveEndpoints_shouldNotBePublic() throws Exception {
        mockMvc.perform(get("/actuator/prometheus"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/swagger-ui/index.html"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/actuator/prometheus")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"))))
            .andExpect(status().isForbidden());
    }

    @Test
    void locataire_shouldBeForbiddenEvenForRead() throws Exception {
        mockMvc.perform(get("/api/v1/maintenance/prestataires")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_LOCATAIRE"))))
            .andExpect(status().isForbidden());
    }

    @Test
    void proprietaire_canReadButCannotCreate() throws Exception {
        when(prestataireService.list(true, null)).thenReturn(List.of());

        mockMvc.perform(get("/api/v1/maintenance/prestataires")
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
            .andExpect(status().isOk());

        mockMvc.perform(post("/api/v1/maintenance/prestataires")
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY)
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_PROPRIETAIRE"))))
            .andExpect(status().isForbidden());
    }

    @Test
    void gestionnaire_canCreatePrestataire() throws Exception {
        when(prestataireService.create(any())).thenReturn(
            new PrestataireDto(1L, "Plomberie Sud", "PLOMBERIE", "sud@plomb.ma", "0600000000", true, LocalDateTime.now())
        );

        mockMvc.perform(post("/api/v1/maintenance/prestataires")
                .contentType(MediaType.APPLICATION_JSON)
                .content(VALID_BODY)
                .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_GESTIONNAIRE"))))
            .andExpect(status().isCreated());
    }
}
