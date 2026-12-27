package com.immogest.web;

import com.immogest.web.filter.RoleAuthorizationFilter;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import jakarta.security.enterprise.CallerPrincipal;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

class RoleAuthorizationFilterTest {

    @Test
    void anonymousUserAccessingProtectedRouteIsRedirectedToLogin() throws Exception {
        RoleAuthorizationFilter filter = new RoleAuthorizationFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getRequestURI()).thenReturn("/immogest/gestion/biens/nouveau");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(CurrentUserView.anonymous());

        filter.doFilter(req, res, chain);

        verify(res).sendRedirect("/immogest/connexion");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void locataireAccessingManagerRouteReceives403() throws Exception {
        RoleAuthorizationFilter filter = new RoleAuthorizationFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getRequestURI()).thenReturn("/immogest/gestion/proprietaires/nouveau");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_loc1", Role.LOCATAIRE, "Locataire", null));
        when(req.getRequestDispatcher(RoleAuthorizationFilter.VIEW_403)).thenReturn(dispatcher);

        filter.doFilter(req, res, chain);

        verify(res).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(req, res);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void gestionnaireCanAccessManagerRoute() throws Exception {
        RoleAuthorizationFilter filter = new RoleAuthorizationFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getRequestURI()).thenReturn("/immogest/gestion/biens/nouveau");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_mgr1", Role.GESTIONNAIRE, "Manager", null));

        filter.doFilter(req, res, chain);

        verify(chain).doFilter(req, res);
    }

    @Test
    void principalWithoutKnownRoleGetsNoDefaultRole() throws Exception {
        // S-02 regression: a container principal with no known role must not
        // silently become LOCATAIRE and reach the tenant area.
        RoleAuthorizationFilter filter = new RoleAuthorizationFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getRequestURI()).thenReturn("/immogest/locataire/mon-logement");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getUserPrincipal()).thenReturn(new CallerPrincipal("user_sans_role"));

        filter.doFilter(req, res, chain);

        verify(res).sendRedirect("/immogest/connexion");
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void publicListingsRouteIsAccessibleAnonymously() throws Exception {
        RoleAuthorizationFilter filter = new RoleAuthorizationFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getRequestURI()).thenReturn("/immogest/biens");
        when(req.getContextPath()).thenReturn("/immogest");

        filter.doFilter(req, res, chain);

        verify(chain).doFilter(req, res);
    }
}
