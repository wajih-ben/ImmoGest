package com.immogest.web.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.immogest.web.config.WebAppConfig;
import com.immogest.web.filter.CsrfFilter;
import com.immogest.web.filter.RoleAuthorizationFilter;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.servlet.PropertyAiAssistServlet;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PropertyAiAssistServletTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Test
    void returnsJsonSuggestionFromFormPost() throws Exception {
        PropertyListingAiService service = new PropertyListingAiService(
                new OpenAiClient(new WebAppConfig(k -> null), (u, k, p) -> null)
        );
        PropertyAiAssistServlet servlet = new PropertyAiAssistServlet(service);

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        StringWriter body = new StringWriter();
        when(req.getMethod()).thenReturn("POST");
        when(req.getContentType()).thenReturn("application/x-www-form-urlencoded");
        when(req.getParameter("type")).thenReturn("APPARTEMENT");
        when(req.getParameter("ville")).thenReturn("Casablanca");
        when(req.getParameter("surface")).thenReturn("70,5");
        when(req.getParameter("nbPieces")).thenReturn("3");
        when(res.getWriter()).thenReturn(new PrintWriter(body));

        servlet.service(req, res);

        verify(res).setStatus(HttpServletResponse.SC_OK);
        JsonNode json = MAPPER.readTree(body.toString());
        assertEquals("fallback", json.get("source").asText());
        assertTrue(json.get("estimatedRentMad").asInt() > 0);
        assertFalse(json.get("descriptionFr").asText().isBlank());
        assertFalse(json.get("descriptionEn").asText().isBlank());
    }

    @Test
    void returnsJsonSuggestionFromJsonPostAndRejectsInvalidSurface() throws Exception {
        PropertyListingAiService service = new PropertyListingAiService(
                new OpenAiClient(new WebAppConfig(k -> null), (u, k, p) -> null)
        );
        PropertyAiAssistServlet servlet = new PropertyAiAssistServlet(service);

        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        StringWriter body = new StringWriter();
        byte[] payload = "{\"type\":\"MAISON\",\"ville\":\"Tanger\",\"surface\":120,\"nbPieces\":4,\"garage\":true}"
                .getBytes(StandardCharsets.UTF_8);
        when(req.getMethod()).thenReturn("POST");
        when(req.getContentType()).thenReturn("application/json");
        when(req.getInputStream()).thenReturn(streamOf(payload));
        when(res.getWriter()).thenReturn(new PrintWriter(body));

        servlet.service(req, res);

        verify(res).setStatus(HttpServletResponse.SC_OK);
        JsonNode json = MAPPER.readTree(body.toString());
        assertEquals("fallback", json.get("source").asText());

        HttpServletRequest badReq = mock(HttpServletRequest.class);
        HttpServletResponse badRes = mock(HttpServletResponse.class);
        StringWriter errBody = new StringWriter();
        when(badReq.getMethod()).thenReturn("POST");
        when(badReq.getParameter("surface")).thenReturn("-10");
        when(badRes.getWriter()).thenReturn(new PrintWriter(errBody));

        servlet.service(badReq, badRes);
        verify(badRes).setStatus(HttpServletResponse.SC_BAD_REQUEST);
    }

    @Test
    void endpointIsProtectedByGestionnaireRbacAndCsrfFilter() throws Exception {
        RoleAuthorizationFilter rbac = new RoleAuthorizationFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher rd = mock(RequestDispatcher.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getRequestURI()).thenReturn("/immogest/gestion/biens/ai-assist");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_loc1", Role.LOCATAIRE, "Locataire", "loc@test.ma"));
        when(req.getRequestDispatcher(RoleAuthorizationFilter.VIEW_403)).thenReturn(rd);

        rbac.doFilter(req, res, chain);
        verify(res).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);

        CsrfFilter csrf = new CsrfFilter();
        HttpServletRequest csrfReq = mock(HttpServletRequest.class);
        HttpServletResponse csrfRes = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        when(csrfReq.getRequestURI()).thenReturn("/immogest/gestion/biens/ai-assist");
        when(csrfReq.getContextPath()).thenReturn("/immogest");
        when(csrfReq.getMethod()).thenReturn("POST");
        when(csrfReq.getSession(false)).thenReturn(session);
        when(csrfReq.getSession(true)).thenReturn(session);
        when(csrfReq.getRequestDispatcher(CsrfFilter.VIEW_403)).thenReturn(rd);

        csrf.doFilter(csrfReq, csrfRes, chain);
        verify(csrfRes).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verifyNoInteractions(chain);
    }

    private static ServletInputStream streamOf(byte[] bytes) {
        ByteArrayInputStream in = new ByteArrayInputStream(bytes);
        return new ServletInputStream() {
            @Override public boolean isFinished() { return in.available() == 0; }
            @Override public boolean isReady() { return true; }
            @Override public void setReadListener(ReadListener readListener) {}
            @Override public int read() { return in.read(); }
        };
    }
}
