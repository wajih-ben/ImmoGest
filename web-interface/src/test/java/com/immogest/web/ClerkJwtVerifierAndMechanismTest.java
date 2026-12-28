package com.immogest.web;

import com.immogest.web.config.WebAppConfig;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.ClerkJwtVerifier;
import com.immogest.web.security.ClerkPrincipal;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import jakarta.security.enterprise.AuthenticationStatus;
import jakarta.security.enterprise.CallerPrincipal;
import jakarta.security.enterprise.authentication.mechanism.http.HttpMessageContext;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class ClerkJwtVerifierAndMechanismTest {

    private static final String ISSUER = "https://immogest.clerk.accounts.dev";
    private static final String KID = "kid-test-1";
    private static final Instant NOW = Instant.parse("2026-12-25T14:00:00Z");

    private static KeyPair keyPair;
    private static ClerkJwtVerifier verifier;

    @BeforeAll
    static void setupKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();

        WebAppConfig config = new WebAppConfig(Map.of(
                "CLERK_ISSUER_URL", ISSUER,
                "CLERK_JWKS_URL", ISSUER + "/.well-known/jwks.json"
        )::get);
        verifier = new ClerkJwtVerifier(
                config,
                url -> Map.of(KID, (RSAPublicKey) keyPair.getPublic()),
                Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void verifiesValidTokenAndExtractsRole() throws Exception {
        String jwt = signJwt(
                "{\"alg\":\"RS256\",\"kid\":\"" + KID + "\"}",
                "{\"iss\":\"" + ISSUER + "\",\"sub\":\"user_3abc\",\"role\":\"GESTIONNAIRE\",\"name\":\"Sara Bennani\",\"exp\":" + (NOW.getEpochSecond() + 300) + "}",
                keyPair.getPrivate()
        );

        Optional<ClerkJwtVerifier.VerifiedToken> result = verifier.verify(jwt);

        assertTrue(result.isPresent());
        assertEquals("user_3abc", result.get().subject());
        assertEquals(Role.GESTIONNAIRE, result.get().role());
        assertEquals("Sara Bennani", result.get().displayName());
    }

    @Test
    void defaultsMissingRoleToLocataireAndRejectsUnknownRole() throws Exception {
        String missingRole = signJwt(
                "{\"alg\":\"RS256\",\"kid\":\"" + KID + "\"}",
                "{\"iss\":\"" + ISSUER + "\",\"sub\":\"user_loc99\",\"exp\":" + (NOW.getEpochSecond() + 300) + "}",
                keyPair.getPrivate()
        );
        String unknownRole = signJwt(
                "{\"alg\":\"RS256\",\"kid\":\"" + KID + "\"}",
                "{\"iss\":\"" + ISSUER + "\",\"sub\":\"user_loc99\",\"role\":\"SUPERUSER\",\"exp\":" + (NOW.getEpochSecond() + 300) + "}",
                keyPair.getPrivate()
        );

        Optional<ClerkJwtVerifier.VerifiedToken> missingResult = verifier.verify(missingRole);
        assertTrue(missingResult.isPresent());
        assertEquals(Role.LOCATAIRE, missingResult.get().role());
        assertTrue(verifier.verify(unknownRole).isEmpty());
    }

    @Test
    void rejectsExpiredOrWrongIssuerOrAlgNoneTokens() throws Exception {
        String expired = signJwt(
                "{\"alg\":\"RS256\",\"kid\":\"" + KID + "\"}",
                "{\"iss\":\"" + ISSUER + "\",\"sub\":\"user_1\",\"exp\":" + (NOW.getEpochSecond() - 120) + "}",
                keyPair.getPrivate()
        );
        String wrongIssuer = signJwt(
                "{\"alg\":\"RS256\",\"kid\":\"" + KID + "\"}",
                "{\"iss\":\"https://evil.example\",\"sub\":\"user_1\",\"exp\":" + (NOW.getEpochSecond() + 300) + "}",
                keyPair.getPrivate()
        );
        String algNone = Base64.getUrlEncoder().withoutPadding().encodeToString("{\"alg\":\"none\"}".getBytes(StandardCharsets.UTF_8))
                + "." + Base64.getUrlEncoder().withoutPadding().encodeToString("{\"sub\":\"admin\",\"role\":\"ADMIN\"}".getBytes(StandardCharsets.UTF_8))
                + ".";

        assertTrue(verifier.verify(expired).isEmpty());
        assertTrue(verifier.verify(wrongIssuer).isEmpty());
        assertTrue(verifier.verify(algNone).isEmpty());
    }

    @Test
    void mechanismBridgesSessionCookieIntoContainerLogin() throws Exception {
        String jwt = signJwt(
                "{\"alg\":\"RS256\",\"kid\":\"" + KID + "\"}",
                "{\"iss\":\"" + ISSUER + "\",\"sub\":\"user_agent1\",\"public_metadata\":{\"role\":\"AGENT_VISITE\"},\"exp\":" + (NOW.getEpochSecond() + 300) + "}",
                keyPair.getPrivate()
        );

        ClerkJwtAuthenticationMechanism mechanism = ClerkJwtAuthenticationMechanism.withVerifier(verifier);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpMessageContext ctx = mock(HttpMessageContext.class);

        when(req.getCookies()).thenReturn(new Cookie[]{new Cookie("__session", jwt)});
        when(ctx.notifyContainerAboutLogin(any(CallerPrincipal.class), eq(Set.of(Role.AGENT_VISITE))))
                .thenReturn(AuthenticationStatus.SUCCESS);

        AuthenticationStatus status = mechanism.validateRequest(req, res, ctx);

        assertEquals(AuthenticationStatus.SUCCESS, status);
        verify(req).setAttribute(eq(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER),
                argThat(attr -> attr instanceof CurrentUserView view
                        && view.authenticated()
                        && "user_agent1".equals(view.subject())
                        && Role.AGENT_VISITE.equals(view.role())));
        verify(ctx).notifyContainerAboutLogin(
                argThat((CallerPrincipal p) -> p instanceof ClerkPrincipal principal
                        && "user_agent1".equals(principal.getName())
                        && "user_agent1".equals(principal.subject())
                        && Role.AGENT_VISITE.equals(principal.role())),
                eq(Set.of(Role.AGENT_VISITE))
        );
    }

    @Test
    void rejectsTokenSignedWithAnotherKey() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        KeyPair attackerKeys = generator.generateKeyPair();
        String forged = signJwt(
                "{\"alg\":\"RS256\",\"kid\":\"" + KID + "\"}",
                "{\"iss\":\"" + ISSUER + "\",\"sub\":\"user_attacker\",\"role\":\"ADMIN\",\"exp\":" + (NOW.getEpochSecond() + 300) + "}",
                attackerKeys.getPrivate()
        );

        assertTrue(verifier.verify(forged).isEmpty());
    }

    @Test
    void mechanismRejectsProtectedApiWithoutToken() {
        ClerkJwtAuthenticationMechanism mechanism = ClerkJwtAuthenticationMechanism.withVerifier(verifier);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpMessageContext ctx = mock(HttpMessageContext.class);

        when(req.getRequestURI()).thenReturn("/immogest/api/v1/biens/42");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getMethod()).thenReturn("GET");
        when(ctx.responseUnauthorized()).thenReturn(AuthenticationStatus.SEND_FAILURE);

        assertEquals(AuthenticationStatus.SEND_FAILURE, mechanism.validateRequest(req, res, ctx));
        verify(ctx).responseUnauthorized();
        verify(ctx, never()).doNothing();
    }

    @Test
    void mechanismLeavesPublicApiAndPagesAnonymous() {
        ClerkJwtAuthenticationMechanism mechanism = ClerkJwtAuthenticationMechanism.withVerifier(verifier);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpMessageContext ctx = mock(HttpMessageContext.class);
        when(ctx.doNothing()).thenReturn(AuthenticationStatus.SUCCESS);

        HttpServletRequest publicApi = mock(HttpServletRequest.class);
        when(publicApi.getRequestURI()).thenReturn("/immogest/api/v1/biens");
        when(publicApi.getContextPath()).thenReturn("/immogest");
        when(publicApi.getMethod()).thenReturn("GET");
        assertEquals(AuthenticationStatus.SUCCESS, mechanism.validateRequest(publicApi, res, ctx));

        HttpServletRequest page = mock(HttpServletRequest.class);
        when(page.getRequestURI()).thenReturn("/immogest/accueil");
        when(page.getContextPath()).thenReturn("/immogest");
        when(page.getMethod()).thenReturn("GET");
        assertEquals(AuthenticationStatus.SUCCESS, mechanism.validateRequest(page, res, ctx));

        verify(ctx, times(2)).doNothing();
        verify(ctx, never()).responseUnauthorized();
    }

    private static String signJwt(String headerJson, String payloadJson, PrivateKey privateKey) throws Exception {
        Base64.Encoder enc = Base64.getUrlEncoder().withoutPadding();
        String signingInput = enc.encodeToString(headerJson.getBytes(StandardCharsets.UTF_8))
                + "."
                + enc.encodeToString(payloadJson.getBytes(StandardCharsets.UTF_8));
        Signature signer = Signature.getInstance("SHA256withRSA");
        signer.initSign(privateKey);
        signer.update(signingInput.getBytes(StandardCharsets.US_ASCII));
        return signingInput + "." + enc.encodeToString(signer.sign());
    }
}
