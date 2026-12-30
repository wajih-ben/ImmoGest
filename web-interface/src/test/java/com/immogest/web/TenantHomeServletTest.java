package com.immogest.web;

import com.immogest.web.portal.TenantHomeService;
import com.immogest.web.portal.TenantHomeService.TenantHomeDto;
import com.immogest.web.portal.TenantHomeService.TenantHomeView;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.servlet.TenantHomeServlet;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TenantHomeServletTest {

    @Test
    void anonymousVisitorIsRedirectedToLogin() throws Exception {
        TenantHomeServlet servlet = new TenantHomeServlet(mock(TenantHomeService.class));
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(CurrentUserView.anonymous());

        servlet.service(req, res);

        verify(res).sendRedirect("/immogest/connexion");
    }

    @Test
    void managerCannotOpenTenantHome() throws Exception {
        TenantHomeServlet servlet = new TenantHomeServlet(mock(TenantHomeService.class));
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_mgr", Role.GESTIONNAIRE, "Manager", null));
        when(req.getRequestDispatcher("/WEB-INF/jsp/error/403.jsp")).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(res).setStatus(403);
        verify(dispatcher).forward(req, res);
    }

    @Test
    void tenantSeesReservedHome() throws Exception {
        TenantHomeService service = mock(TenantHomeService.class);
        TenantHomeDto home = reservedHome();
        when(service.loadForSubject("user_loc")).thenReturn(new TenantHomeView(home));
        TenantHomeServlet servlet = new TenantHomeServlet(service);

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_loc", Role.LOCATAIRE, "Yassine", null));
        when(req.getRequestDispatcher(TenantHomeServlet.VIEW)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute("tenantHome", new TenantHomeView(home));
        verify(dispatcher).forward(req, res);
    }

    @Test
    void tenantWithoutReservationGetsEmptyView() throws Exception {
        TenantHomeService service = mock(TenantHomeService.class);
        when(service.loadForSubject("user_loc")).thenReturn(new TenantHomeView(null));
        TenantHomeServlet servlet = new TenantHomeServlet(service);

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_loc", Role.LOCATAIRE, "Yassine", null));
        when(req.getRequestDispatcher(TenantHomeServlet.VIEW)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute("tenantHome", new TenantHomeView(null));
        verify(dispatcher).forward(req, res);
        verify(res, never()).sendError(404);
    }

    @Test
    void serviceLoadsReservedHomeWhenNoLeaseExists() {
        EntityManager em = mock(EntityManager.class);
        Query leaseQuery = mock(Query.class);
        Query reservedQuery = mock(Query.class);
        when(em.createNativeQuery(anyString())).thenReturn(leaseQuery, reservedQuery);
        when(leaseQuery.setParameter("sub", "user_loc")).thenReturn(leaseQuery);
        when(leaseQuery.setMaxResults(1)).thenReturn(leaseQuery);
        when(leaseQuery.getResultList()).thenReturn(List.of());
        when(reservedQuery.setParameter("sub", "user_loc")).thenReturn(reservedQuery);
        when(reservedQuery.setMaxResults(1)).thenReturn(reservedQuery);
        LocalDateTime deadline = LocalDateTime.of(2027, 1, 2, 17, 26, 40);
        when(reservedQuery.getResultList()).thenReturn(List.<Object[]>of(new Object[]{
                2L, "apt-2", "APPARTEMENT", "Hamria", "Meknes", "Hamria", "50000",
                new BigDecimal("68.00"), 3, new BigDecimal("4200.00"), new BigDecimal("200.00"), "RESERVE",
                2L, "RETENUE", Timestamp.valueOf(deadline),
                null, null, null, null, null, null, null, null
        }));

        TenantHomeView view = new TenantHomeService(em).loadForSubject("user_loc");

        assertTrue(view.hasHome());
        assertEquals("apt-2", view.home().reference());
        assertEquals("RESERVE", view.home().statutBien());
        assertEquals("RETENUE", view.home().statutCandidature());
        assertEquals(deadline, view.home().dateLimiteSignature());
        assertEquals("02/01/2027 17:26", view.home().dateLimiteSignatureLabel());
        assertTrue(view.home().reserved());
        assertFalse(view.home().hasLease());
    }

    @Test
    void servicePrefersActiveLeaseOverReservedOffer() {
        EntityManager em = mock(EntityManager.class);
        Query leaseQuery = mock(Query.class);
        when(em.createNativeQuery(anyString())).thenReturn(leaseQuery);
        when(leaseQuery.setParameter("sub", "user_loc")).thenReturn(leaseQuery);
        when(leaseQuery.setMaxResults(1)).thenReturn(leaseQuery);
        when(leaseQuery.getResultList()).thenReturn(List.<Object[]>of(new Object[]{
                2L, "apt-2", "APPARTEMENT", "Hamria", "Meknes", "Hamria", "50000",
                new BigDecimal("68.00"), 3, new BigDecimal("4200.00"), new BigDecimal("200.00"), "LOUE",
                2L, "ACCEPTEE", null,
                9L, "BAIL-2", java.sql.Date.valueOf("2027-01-05"), java.sql.Date.valueOf("2028-01-04"),
                new BigDecimal("4200.00"), new BigDecimal("200.00"), new BigDecimal("4200.00"), "ACTIF"
        }));

        TenantHomeView view = new TenantHomeService(em).loadForSubject("user_loc");

        assertTrue(view.home().rented());
        assertTrue(view.home().hasLease());
        assertEquals("BAIL-2", view.home().bailReference());
        assertEquals("ACTIF", view.home().statutBail());
    }

    @Test
    void serviceRejectsBlankSubject() {
        TenantHomeService service = new TenantHomeService(mock(EntityManager.class));
        assertThrows(SecurityException.class, () -> service.loadForSubject(" "));
        assertNull(new TenantHomeView(null).home());
    }

    private static TenantHomeDto reservedHome() {
        return new TenantHomeDto(
                2L, "apt-2", "APPARTEMENT", "Hamria", "Meknes", "Hamria", "50000",
                new BigDecimal("68.00"), 3, new BigDecimal("4200.00"), new BigDecimal("200.00"),
                "RESERVE", 2L, "RETENUE", LocalDateTime.of(2027, 1, 2, 17, 26),
                null, "", null, null, null, null, null, ""
        );
    }
}
