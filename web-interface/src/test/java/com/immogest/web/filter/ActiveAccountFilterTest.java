package com.immogest.web.filter;

import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.LocalUserProfileService;
import com.immogest.web.security.Role;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import static org.mockito.Mockito.*;

/** 0.77: deactivated local account is cut off web + API, valid JWT or not. */
class ActiveAccountFilterTest {

    @Test
    void deactivatedUserIsRejectedOnWebRoute() throws Exception {
        LocalUserProfileService profiles = mock(LocalUserProfileService.class);
        when(profiles.lookupAccount("user_off")).thenReturn(new LocalUserProfileService.AccountLookup("user_off", new LocalUserProfileService.LocalAccount(false, "User", "", "user@example.test")));
        ActiveAccountFilter filter = new ActiveAccountFilter(profiles);
        HttpServletRequest req = request("/immogest/gestion/biens", "user_off");
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getRequestDispatcher(RoleAuthorizationFilter.VIEW_403)).thenReturn(dispatcher);

        filter.doFilter(req, res, chain);

        verify(res).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(req, res);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void deactivatedUserIsRejectedOnApi() throws Exception {
        LocalUserProfileService profiles = mock(LocalUserProfileService.class);
        when(profiles.lookupAccount("user_off")).thenReturn(new LocalUserProfileService.AccountLookup("user_off", new LocalUserProfileService.LocalAccount(false, "User", "", "user@example.test")));
        ActiveAccountFilter filter = new ActiveAccountFilter(profiles);
        HttpServletRequest req = request("/immogest/api/v1/biens/42", "user_off");
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(req, res, chain);

        verify(res).sendError(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void activeAndAnonymousUsersPass() throws Exception {
        LocalUserProfileService profiles = mock(LocalUserProfileService.class);
        when(profiles.lookupAccount("user_on")).thenReturn(new LocalUserProfileService.AccountLookup("user_on", new LocalUserProfileService.LocalAccount(true, "User", "", "user@example.test")));
        ActiveAccountFilter filter = new ActiveAccountFilter(profiles);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        HttpServletRequest active = request("/immogest/gestion/biens", "user_on");
        filter.doFilter(active, res, chain);
        verify(chain).doFilter(active, res);

        HttpServletRequest anon = mock(HttpServletRequest.class);
        when(anon.getRequestURI()).thenReturn("/immogest/gestion/biens");
        when(anon.getContextPath()).thenReturn("/immogest");
        when(anon.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(CurrentUserView.anonymous());
        filter.doFilter(anon, res, chain);
        verify(chain).doFilter(anon, res);
    }

    @Test
    void deactivatedUserCanStillReachLoginAndPublicPages() throws Exception {
        LocalUserProfileService profiles = mock(LocalUserProfileService.class);
        when(profiles.lookupAccount("user_off")).thenReturn(new LocalUserProfileService.AccountLookup("user_off", new LocalUserProfileService.LocalAccount(false, "User", "", "user@example.test")));
        ActiveAccountFilter filter = new ActiveAccountFilter(profiles);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        HttpServletRequest login = request("/immogest/connexion", "user_off");
        filter.doFilter(login, res, chain);
        verify(chain).doFilter(login, res);
        HttpServletRequest catalog = request("/immogest/biens", "user_off");
        filter.doFilter(catalog, res, chain);
        verify(chain).doFilter(catalog, res);
        HttpServletRequest detail = request("/immogest/biens/42", "user_off");
        filter.doFilter(detail, res, chain);
        verify(chain).doFilter(detail, res);
        verify(profiles, never()).lookupAccount(anyString());
    }

    private HttpServletRequest request(String uri, String subject) {
        HttpServletRequest req = mock(HttpServletRequest.class);
        when(req.getRequestURI()).thenReturn(uri);
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, subject, Role.GESTIONNAIRE, "User", null));
        return req;
    }
}
