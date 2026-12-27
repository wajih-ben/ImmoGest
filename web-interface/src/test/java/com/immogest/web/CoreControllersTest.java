package com.immogest.web;

import com.immogest.web.listener.AppLifecycleListener;
import com.immogest.web.config.WebAppConfig;
import com.immogest.web.servlet.AuthServlet;
import com.immogest.web.servlet.HomeServlet;
import com.immogest.web.servlet.LanguageServlet;
import com.immogest.web.support.FlashMessages;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.SessionCookieConfig;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class CoreControllersTest {

    @Test
    void homeServletForwardsToHomeJspAndConsumesFlash() throws Exception {
        HomeServlet servlet = new HomeServlet();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        session.setAttribute(FlashMessages.SESSION_KEY, new FlashMessages.Flash("success", "auth.logged_out", "<script>xss</script>"));
        when(req.getMethod()).thenReturn("GET");
        when(req.getSession(false)).thenReturn(session);
        when(req.getRequestDispatcher("/WEB-INF/jsp/home.jsp")).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute(eq(FlashMessages.REQUEST_ATTR), any(FlashMessages.Flash.class));
        assertNull(session.getAttribute(FlashMessages.SESSION_KEY));
        verify(dispatcher).forward(req, res);
    }

    @Test
    void languageServletBlocksExternalOpenRedirects() throws Exception {
        LanguageServlet servlet = new LanguageServlet();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getSession(true)).thenReturn(session);
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getParameter("lang")).thenReturn("en");
        when(req.getParameter("redirect")).thenReturn("https://evil.example/phish");

        servlet.service(req, res);

        assertEquals("en", session.getAttribute(LanguageServlet.SESSION_LOCALE_ATTR));
        verify(res).sendRedirect("/immogest/accueil");
    }

    @Test
    void authServletLogoutInvalidatesSessionAndClearsClerkCookie() throws Exception {
        AuthServlet servlet = new AuthServlet();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getServletPath()).thenReturn("/deconnexion");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(false)).thenReturn(session);
        when(req.getSession(true)).thenReturn(session);

        servlet.service(req, res);

        verify(session).invalidate();
        verify(res).addCookie(argThat((Cookie c) -> "__session".equals(c.getName()) && c.getMaxAge() == 0 && c.isHttpOnly()));
        verify(res).sendRedirect("/immogest/accueil");
    }

    @Test
    void lifecycleListenerNeverExposesSecretKey() {
        WebAppConfig config = new WebAppConfig(Map.of(
                "CLERK_PUBLISHABLE_KEY", "pk_test_demo123",
                "CLERK_SECRET_KEY", "sk_test_supersecret"
        )::get);
        AppLifecycleListener listener = new AppLifecycleListener(config);
        ServletContext context = mock(ServletContext.class);
        SessionCookieConfig sessionCookie = mock(SessionCookieConfig.class);
        when(context.getSessionCookieConfig()).thenReturn(sessionCookie);

        listener.contextInitialized(new ServletContextEvent(context));

        verify(sessionCookie).setHttpOnly(true);
        // S-13 : profil HTTPS inactif par defaut, demo HTTP preservee.
        verify(sessionCookie).setSecure(false);
        verify(sessionCookie).setAttribute("SameSite", "Lax");

        verify(context).setAttribute(AppLifecycleListener.ATTR_CLERK_PUBLISHABLE_KEY, "pk_test_demo123");
        verify(context).setAttribute(AppLifecycleListener.ATTR_CLERK_ENABLED, true);
        verify(context, never()).setAttribute(anyString(), eq("sk_test_supersecret"));
    }

    private static HttpSession mockSession() {
        HttpSession session = mock(HttpSession.class);
        Map<String, Object> attrs = new HashMap<>();
        doAnswer(inv -> attrs.put(inv.getArgument(0), inv.getArgument(1)))
                .when(session).setAttribute(anyString(), any());
        doAnswer(inv -> attrs.remove(inv.getArgument(0)))
                .when(session).removeAttribute(anyString());
        when(session.getAttribute(anyString())).thenAnswer(inv -> attrs.get(inv.getArgument(0)));
        return session;
    }
}
