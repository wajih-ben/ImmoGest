package com.immogest.web.listener;

import com.immogest.core.ejb.ApplicationDraftService;
import com.immogest.web.config.WebAppConfig;
import com.immogest.web.security.CsrfTokens;
import com.immogest.web.servlet.ApplicationDraftServlet;
import jakarta.servlet.ServletContext;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;

import java.util.logging.Logger;

/**
 * Initializes public web configuration on startup and prepares per-session CSRF tokens.
 */
@WebListener
public class AppLifecycleListener implements ServletContextListener, HttpSessionListener {

    public static final String ATTR_CLERK_PUBLISHABLE_KEY = "clerkPublishableKey";
    public static final String ATTR_CLERK_ENABLED = "clerkEnabled";
    public static final String ATTR_ASSET_VERSION = "assetVersion";

    private static final Logger LOGGER = Logger.getLogger(AppLifecycleListener.class.getName());

    private final WebAppConfig config;

    public AppLifecycleListener() {
        this(new WebAppConfig());
    }

    public AppLifecycleListener(WebAppConfig config) {
        this.config = config;
    }

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        ServletContext context = sce.getServletContext();
        // S-10 : cookie de session HttpOnly + SameSite=Lax (la session ne part
        // pas sur les POST cross-site, ce qui renforce le jeton CSRF). Pose en
        // code car le parseur WildFly 31 rejette <attribute> dans web.xml.
        // Secure n'est pas force : il casserait la demo locale en http.
        jakarta.servlet.SessionCookieConfig sessionCookie = context.getSessionCookieConfig();
        if (sessionCookie != null) {
            sessionCookie.setHttpOnly(true);
            sessionCookie.setAttribute("SameSite", "Lax");
        }
        String publishableKey = config.clerkPublishableKey();
        context.setAttribute(ATTR_CLERK_PUBLISHABLE_KEY, publishableKey == null ? "" : publishableKey);
        context.setAttribute(ATTR_CLERK_ENABLED, config.isClerkConfigured());
        context.setAttribute(ATTR_ASSET_VERSION, String.valueOf(System.currentTimeMillis()));
        LOGGER.info(() -> "ImmoGest Web initialized (ClerkJS configured=" + config.isClerkConfigured() + ")");
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        LOGGER.info("ImmoGest Web shutting down");
    }

    @Override
    public void sessionCreated(HttpSessionEvent se) {
        CsrfTokens.getOrCreate(se.getSession());
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent se) {
        Object attr = se.getSession().getAttribute(ApplicationDraftServlet.SESSION_EJB_KEY);
        if (attr instanceof ApplicationDraftService draft) {
            try {
                draft.close();
            } catch (RuntimeException ignored) {
                // Ignore if already evicted or removed.
            }
        }
    }
}
