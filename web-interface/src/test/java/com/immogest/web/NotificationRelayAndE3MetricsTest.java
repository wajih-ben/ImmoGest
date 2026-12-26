package com.immogest.web;

import com.immogest.web.dashboard.E3DashboardMetricsClient;
import com.immogest.web.dashboard.E3DashboardMetricsClient.E3DashboardSummary;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.servlet.NotificationRelayServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class NotificationRelayAndE3MetricsTest {

    @Test
    void relayRejectsNonAdminCaller() throws Exception {
        NotificationRelayServlet servlet = new NotificationRelayServlet();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_loc", Role.LOCATAIRE, "Loc", "loc@test.local"));

        servlet.service(setMethod(req, "GET"), res);

        verify(res).sendError(HttpServletResponse.SC_FORBIDDEN);
    }

    @Test
    void relayAllowsAdminGetStatusAndValidatesPost() throws Exception {
        NotificationRelayServlet servlet = new NotificationRelayServlet();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        StringWriter body = new StringWriter();
        when(res.getWriter()).thenReturn(new PrintWriter(body));
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", "admin@test.local"));
        when(req.getParameter("subject")).thenReturn("user_target");
        when(req.getParameter("titre")).thenReturn("Alerte RM-05");
        when(req.getParameter("contenu")).thenReturn("Test notification");

        servlet.service(setMethod(req, "POST"), res);

        verify(res).setStatus(HttpServletResponse.SC_OK);
        assertTrue(body.toString().contains("\"delivered\":false"));
        assertTrue(body.toString().contains("\"recipientSessions\":0"));
    }

    @Test
    void e3MetricsReturnsUnavailableWhenJwtMissingOrServicesDown() throws Exception {
        HttpClient http = mock(HttpClient.class);
        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenThrow(new java.io.IOException("connection refused"));

        E3DashboardMetricsClient client = new E3DashboardMetricsClient(
                binding -> "http://localhost:8081",
                http
        );

        E3DashboardSummary noJwt = client.fetchSummary(null, "cid-1");
        assertFalse(noJwt.anyAvailable());

        E3DashboardSummary down = client.fetchSummary("jwt-token", "cid-2");
        assertFalse(down.interventions().available());
        assertNull(down.interventions().totalCount());
    }

    @Test
    @SuppressWarnings("unchecked")
    void e3MetricsParsesTotalElementsFromEachService() throws Exception {
        HttpClient http = mock(HttpClient.class);
        HttpResponse<String> r1 = mock(HttpResponse.class);
        when(r1.statusCode()).thenReturn(200);
        when(r1.body()).thenReturn("{\"content\":[],\"totalElements\":12}");

        HttpResponse<String> r2 = mock(HttpResponse.class);
        when(r2.statusCode()).thenReturn(200);
        when(r2.body()).thenReturn("{\"content\":[],\"totalElements\":4}");

        HttpResponse<String> r3 = mock(HttpResponse.class);
        when(r3.statusCode()).thenReturn(503);
        when(r3.body()).thenReturn("");

        when(http.send(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(r1, r2, r3);

        Map<String, String> urls = Map.of(
                E3DashboardMetricsClient.BINDING_MAINTENANCE, "http://localhost:8081",
                E3DashboardMetricsClient.BINDING_INCIDENT, "http://localhost:8082",
                E3DashboardMetricsClient.BINDING_RENT, "http://localhost:8083"
        );
        E3DashboardMetricsClient client = new E3DashboardMetricsClient(urls::get, http);

        E3DashboardSummary summary = client.fetchSummary("jwt-token", "cid-3");
        assertTrue(summary.anyAvailable());
        assertTrue(summary.interventions().available());
        assertEquals(12L, summary.interventions().totalCount());
        assertEquals(4L, summary.incidents().totalCount());
        assertFalse(summary.rentSchedules().available());
    }

    private static HttpServletRequest setMethod(HttpServletRequest req, String method) {
        when(req.getMethod()).thenReturn(method);
        return req;
    }
}
