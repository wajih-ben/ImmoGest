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
        when(http.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenReturn(java.util.concurrent.CompletableFuture.failedFuture(new java.io.IOException("connection refused")));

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

        when(http.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class)))
                .thenAnswer(invocation -> {
                    HttpRequest request = invocation.getArgument(0);
                    return java.util.concurrent.CompletableFuture.completedFuture(switch (request.uri().getPort()) {
                        case 8081 -> r1;
                        case 8082 -> r2;
                        default -> r3;
                    });
                });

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

    @Test
    @SuppressWarnings("unchecked")
    void allThreeRequestsStartBeforeWaitingForAnyResult() throws Exception {
        HttpClient http = mock(HttpClient.class);
        var requestsStarted = new java.util.concurrent.CountDownLatch(3);
        var responses = new java.util.concurrent.ConcurrentHashMap<Integer, java.util.concurrent.CompletableFuture<HttpResponse<String>>>();
        when(http.sendAsync(any(HttpRequest.class), any(HttpResponse.BodyHandler.class))).thenAnswer(invocation -> {
            HttpRequest req = invocation.getArgument(0);
            var pending = new java.util.concurrent.CompletableFuture<HttpResponse<String>>();
            responses.put(req.uri().getPort(), pending);
            requestsStarted.countDown();
            return pending;
        });
        var urls = Map.of(E3DashboardMetricsClient.BINDING_MAINTENANCE, "http://localhost:8081",
                E3DashboardMetricsClient.BINDING_INCIDENT, "http://localhost:8082", E3DashboardMetricsClient.BINDING_RENT, "http://localhost:8083");
        var client = new E3DashboardMetricsClient(urls::get, http);
        var summary = java.util.concurrent.CompletableFuture.supplyAsync(() -> client.fetchSummary("jwt", "test"));
        assertTrue(requestsStarted.await(2, java.util.concurrent.TimeUnit.SECONDS), "Requests must run concurrently");
        assertFalse(summary.isDone());
        for (int port : java.util.List.of(8083, 8082, 8081)) {
            HttpResponse<String> response = mock(HttpResponse.class);
            when(response.statusCode()).thenReturn(200);
            when(response.body()).thenReturn("{\"totalElements\":" + port + "}");
            responses.get(port).complete(response);
        }
        var result = summary.get(1, java.util.concurrent.TimeUnit.SECONDS);
        assertEquals(8081L, result.interventions().totalCount());
        assertEquals(8082L, result.incidents().totalCount());
        assertEquals(8083L, result.rentSchedules().totalCount());
    }

    private static HttpServletRequest setMethod(HttpServletRequest req, String method) {
        when(req.getMethod()).thenReturn(method);
        return req;
    }
}
