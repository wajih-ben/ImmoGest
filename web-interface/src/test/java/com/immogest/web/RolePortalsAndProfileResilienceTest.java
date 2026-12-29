package com.immogest.web;

import com.immogest.web.filter.LocalUserProfileFilter;
import com.immogest.web.portal.AccountantRentsService;
import com.immogest.web.portal.E3PortalClient;
import com.immogest.web.portal.E3PortalClient.PortalListResult;
import com.immogest.web.portal.OwnerPortalService;
import com.immogest.web.portal.OwnerPortalService.OwnerPortfolioView;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.ClerkProfileClient.ProfileUnavailableException;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.LocalUserProfileService;
import com.immogest.web.security.Role;
import com.immogest.web.servlet.AccountantRentsServlet;
import com.immogest.web.servlet.OwnerPortalServlet;
import com.immogest.web.servlet.TechnicianInterventionsServlet;
import jakarta.ejb.EJBException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Field;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class RolePortalsAndProfileResilienceTest {

    @Test
    void technicianServletForwardsForTechnicianAndRejectsOtherRoles() throws Exception {
        E3PortalClient client = mock(E3PortalClient.class);
        when(client.fetchTechnicianPortal(any(), any()))
                .thenReturn(new E3PortalClient.TechnicianPortalData(PortalListResult.unavailable(), PortalListResult.unavailable()));

        TechnicianInterventionsServlet servlet = new TechnicianInterventionsServlet(client);

        HttpServletRequest forbiddenReq = mock(HttpServletRequest.class);
        HttpServletResponse forbiddenRes = mock(HttpServletResponse.class);
        RequestDispatcher errDispatcher = mock(RequestDispatcher.class);
        when(forbiddenReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_loc", Role.LOCATAIRE, "Loc", null));
        when(forbiddenReq.getRequestDispatcher("/WEB-INF/jsp/error/403.jsp")).thenReturn(errDispatcher);
        servlet.service(setMethod(forbiddenReq, "GET"), forbiddenRes);
        verify(forbiddenRes).setStatus(403);

        HttpServletRequest okReq = mock(HttpServletRequest.class);
        HttpServletResponse okRes = mock(HttpServletResponse.class);
        RequestDispatcher okDispatcher = mock(RequestDispatcher.class);
        when(okReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_tech", Role.TECHNICIEN, "Tech", null));
        when(okReq.getHeader("Authorization")).thenReturn("Bearer jwt-tech");
        when(okReq.getRequestDispatcher(TechnicianInterventionsServlet.VIEW)).thenReturn(okDispatcher);
        servlet.service(setMethod(okReq, "GET"), okRes);
        verify(okDispatcher).forward(okReq, okRes);
    }

    @Test
    void ownerPortalServletForwardsForProprietaireAndRejectsOtherRoles() throws Exception {
        OwnerPortalService service = mock(OwnerPortalService.class);
        when(service.loadForSubject("user_owner"))
                .thenReturn(new OwnerPortfolioView(List.of(), List.of(), List.of(), 0, 0));

        OwnerPortalServlet servlet = new OwnerPortalServlet(service);

        HttpServletRequest forbiddenReq = mock(HttpServletRequest.class);
        HttpServletResponse forbiddenRes = mock(HttpServletResponse.class);
        RequestDispatcher errDispatcher = mock(RequestDispatcher.class);
        when(forbiddenReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_tech", Role.TECHNICIEN, "Tech", null));
        when(forbiddenReq.getRequestDispatcher("/WEB-INF/jsp/error/403.jsp")).thenReturn(errDispatcher);
        servlet.service(setMethod(forbiddenReq, "GET"), forbiddenRes);
        verify(forbiddenRes).setStatus(403);

        HttpServletRequest okReq = mock(HttpServletRequest.class);
        HttpServletResponse okRes = mock(HttpServletResponse.class);
        RequestDispatcher okDispatcher = mock(RequestDispatcher.class);
        when(okReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_owner", Role.PROPRIETAIRE, "Owner", null));
        when(okReq.getRequestDispatcher(OwnerPortalServlet.VIEW)).thenReturn(okDispatcher);
        servlet.service(setMethod(okReq, "GET"), okRes);
        verify(okReq).setAttribute(eq("portfolio"), any(OwnerPortfolioView.class));
        verify(okDispatcher).forward(okReq, okRes);
    }

    @Test
    void ownerCanOpenOnlyOwnProperty() throws Exception {
        OwnerPortalService service = mock(OwnerPortalService.class);
        var property = new OwnerPortalService.OwnerPropertyDto(7L, "APT-7", "APPARTEMENT", "Meknes",
                null, java.math.BigDecimal.TEN, 2, java.math.BigDecimal.ONE,
                java.math.BigDecimal.ZERO, "LOUE");
        when(service.loadForSubject("user_owner"))
                .thenReturn(new OwnerPortfolioView(List.of(property), List.of(), List.of(), 1, 0));
        OwnerPortalServlet servlet = new OwnerPortalServlet(service);

        HttpServletRequest ownReq = mock(HttpServletRequest.class);
        HttpServletResponse ownRes = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(ownReq.getMethod()).thenReturn("GET");
        when(ownReq.getParameter("bienId")).thenReturn("7");
        when(ownReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_owner", Role.PROPRIETAIRE, "Owner", null));
        when(ownReq.getRequestDispatcher(OwnerPortalServlet.VIEW)).thenReturn(dispatcher);
        servlet.service(ownReq, ownRes);
        verify(ownReq).setAttribute("selectedProperty", property);
        verify(dispatcher).forward(ownReq, ownRes);

        HttpServletRequest foreignReq = mock(HttpServletRequest.class);
        HttpServletResponse foreignRes = mock(HttpServletResponse.class);
        when(foreignReq.getMethod()).thenReturn("GET");
        when(foreignReq.getParameter("bienId")).thenReturn("8");
        when(foreignReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_owner", Role.PROPRIETAIRE, "Owner", null));
        servlet.service(foreignReq, foreignRes);
        verify(foreignRes).sendError(404);
    }

    @Test
    void accountantServletForwardsForComptableAndRejectsOtherRoles() throws Exception {
        AccountantRentsService rentsService = mock(AccountantRentsService.class);
        when(rentsService.listActiveAndRecentLeases()).thenReturn(List.of());
        E3PortalClient client = mock(E3PortalClient.class);
        when(client.fetchAccountantPortal(any(), any(), any()))
                .thenReturn(new E3PortalClient.AccountantPortalData(PortalListResult.unavailable(), new PortalListResult<>(true, List.of())));

        AccountantRentsServlet servlet = new AccountantRentsServlet(rentsService, client);

        HttpServletRequest forbiddenReq = mock(HttpServletRequest.class);
        HttpServletResponse forbiddenRes = mock(HttpServletResponse.class);
        RequestDispatcher errDispatcher = mock(RequestDispatcher.class);
        when(forbiddenReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_owner", Role.PROPRIETAIRE, "Owner", null));
        when(forbiddenReq.getRequestDispatcher("/WEB-INF/jsp/error/403.jsp")).thenReturn(errDispatcher);
        servlet.service(setMethod(forbiddenReq, "GET"), forbiddenRes);
        verify(forbiddenRes).setStatus(403);

        HttpServletRequest okReq = mock(HttpServletRequest.class);
        HttpServletResponse okRes = mock(HttpServletResponse.class);
        RequestDispatcher okDispatcher = mock(RequestDispatcher.class);
        when(okReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_acc", Role.COMPTABLE, "Comptable", null));
        when(okReq.getRequestDispatcher(AccountantRentsServlet.VIEW)).thenReturn(okDispatcher);
        servlet.service(setMethod(okReq, "GET"), okRes);
        verify(okDispatcher).forward(okReq, okRes);
    }

    @Test
    @SuppressWarnings("unchecked")
    void e3PortalClientParsesRealE3DtosAndHandlesOfflineGracefully() throws Exception {
        HttpClient http = mock(HttpClient.class);
        when(http.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenAnswer(inv -> {
                    HttpRequest req = inv.getArgument(0);
                    String path = req.uri().getPath() + (req.uri().getQuery() != null ? "?" + req.uri().getQuery() : "");
                    HttpResponse<String> resp = mock(HttpResponse.class);
                    when(resp.statusCode()).thenReturn(200);
                    if (path.startsWith("/api/v1/maintenance/interventions")) {
                        when(resp.body()).thenReturn("{\"content\":[{\"id\":7,\"bienId\":12,\"incidentId\":3,\"titre\":\"Fuite\",\"description\":\"Fuite cuisine\",\"statut\":\"PLANIFIEE\",\"dateCreation\":\"2026-12-29T10:00:00\"}]}");
                    } else if (path.startsWith("/api/v1/rents/loyers")) {
                        when(resp.body()).thenReturn("{\"content\":[{\"id\":11,\"bailId\":42,\"mois\":4,\"annee\":2026,\"montantTotal\":4500.00,\"statut\":\"EMIS\"}]}");
                    } else if (path.equals("/api/v1/rents/impayes?bailId=42")) {
                        when(resp.body()).thenReturn("[{\"id\":9,\"appelLoyerId\":11,\"bailId\":42,\"montantCouvert\":4500.00,\"statutGarantie\":\"DECLAREE\"}]");
                    } else {
                        when(resp.statusCode()).thenReturn(400);
                        when(resp.body()).thenReturn("");
                    }
                    return CompletableFuture.completedFuture(resp);
                });

        E3PortalClient client = new E3PortalClient(binding -> "http://localhost:8081", http);
        var interventions = client.fetchInterventions("jwt-1", "cid-1");
        assertTrue(interventions.available());
        assertEquals(1, interventions.items().size());
        assertEquals("Fuite cuisine", interventions.items().get(0).description());
        assertEquals("2026-12-29T10:00:00", interventions.items().get(0).datePlanifiee());

        var rentCalls = client.fetchRentCalls("jwt-1", "cid-1");
        assertTrue(rentCalls.available());
        assertEquals("04/2026", rentCalls.items().get(0).periode());
        assertEquals("4500.0", rentCalls.items().get(0).montantTotal());

        var overdue = client.fetchOverdueCases("jwt-1", "cid-1", List.of(42L));
        assertTrue(overdue.available());
        assertEquals(1, overdue.items().size());
        assertEquals("4500.0", overdue.items().get(0).montantDu());
        assertEquals("DECLAREE", overdue.items().get(0).statutGarantie());

        assertFalse(client.fetchInterventions(null, "cid-1").available());
    }

    @Test
    void localUserProfileFilterDegradesGracefullyOnAccueilButFailsClosedOnProtectedRoutes() throws Exception {
        LocalUserProfileService profiles = mock(LocalUserProfileService.class);
        when(profiles.ensureProfile(any(), any()))
                .thenThrow(new EJBException(new ProfileUnavailableException()));

        LocalUserProfileFilter filter = new LocalUserProfileFilter();
        Field f = LocalUserProfileFilter.class.getDeclaredField("profiles");
        f.setAccessible(true);
        f.set(filter, profiles);

        CurrentUserView tech = new CurrentUserView(true, "user_tech1", Role.TECHNICIEN, "Mon compte", null);

        // Public /accueil must NOT return 503 on transient profile sync outage
        HttpServletRequest accueilReq = mock(HttpServletRequest.class);
        HttpServletResponse accueilRes = mock(HttpServletResponse.class);
        FilterChain accueilChain = mock(FilterChain.class);
        when(accueilReq.getRequestURI()).thenReturn("/immogest/accueil");
        when(accueilReq.getContextPath()).thenReturn("/immogest");
        when(accueilReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER)).thenReturn(tech);

        filter.doFilter(accueilReq, accueilRes, accueilChain);
        verify(accueilChain).doFilter(accueilReq, accueilRes);
        verify(accueilRes, never()).setStatus(503);

        // Protected /technicien/interventions MUST still return 503 when profile sync fails
        HttpServletRequest techReq = mock(HttpServletRequest.class);
        HttpServletResponse techRes = mock(HttpServletResponse.class);
        FilterChain techChain = mock(FilterChain.class);
        RequestDispatcher d503 = mock(RequestDispatcher.class);
        when(techReq.getRequestURI()).thenReturn("/immogest/technicien/interventions");
        when(techReq.getContextPath()).thenReturn("/immogest");
        when(techReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER)).thenReturn(tech);
        when(techReq.getRequestDispatcher("/WEB-INF/jsp/error/503.jsp")).thenReturn(d503);

        filter.doFilter(techReq, techRes, techChain);
        verify(techRes).setStatus(503);
        verify(techChain, never()).doFilter(any(), any());
    }

    @Test
    void compiledCssDoesNotHaveNavbarHorizontalScrollbar() throws IOException {
        String css = Files.readString(Path.of("src/main/webapp/assets/css/app.css"));
        assertFalse(css.contains(".ig-desktop-nav{border-top:1px solid var(--color-line);order:3;width:100%;padding-block:4px;overflow-x:auto}"),
                "Navbar must not have horizontal overflow-x:auto scrollbar");
    }

    private static HttpServletRequest setMethod(HttpServletRequest req, String method) {
        when(req.getMethod()).thenReturn(method);
        return req;
    }
}
