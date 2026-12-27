package com.immogest.web;

import com.immogest.web.admin.AdminConsoleService;
import com.immogest.web.admin.AdminConsoleService.AdminActionOutcome;
import com.immogest.web.admin.AdminConsoleService.AdminUserDto;
import com.immogest.web.admin.AdminConsoleService.AgencyDto;
import com.immogest.web.admin.AdminConsoleService.AuditEntryDto;
import com.immogest.web.admin.AdminConsoleService.PropertyTypeDto;
import com.immogest.web.admin.ClerkAdminClient;
import com.immogest.web.config.WebAppConfig;
import com.immogest.web.filter.RoleAuthorizationFilter;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.servlet.AdminUsersServlet;
import jakarta.servlet.FilterChain;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.WriteListener;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AdminConsoleAndServletTest {

    @Test
    void clerkAdminClientUsesServerSecretWithoutExposingItAndValidatesInputs() {
        AtomicReference<String> capturedSecret = new AtomicReference<>();
        AtomicReference<String> capturedPayload = new AtomicReference<>();
        WebAppConfig config = new WebAppConfig(Map.of("CLERK_SECRET_KEY", "sk_test_admin_secret")::get);
        ClerkAdminClient client = new ClerkAdminClient(config, (uid, secret, payload) -> {
            capturedSecret.set(secret);
            capturedPayload.set(payload);
            return 200;
        });

        ClerkAdminClient.SyncResult ok = client.syncUserRole("user_123abc", Role.GESTIONNAIRE);
        assertTrue(ok.synced());
        assertEquals("ok", ok.statusCode());
        assertEquals("sk_test_admin_secret", capturedSecret.get());
        assertTrue(capturedPayload.get().contains("\"GESTIONNAIRE\""));

        assertFalse(client.syncUserRole("", Role.ADMIN).synced());
        assertFalse(client.syncUserRole("../etc/passwd", Role.ADMIN).synced());
        assertThrows(IllegalArgumentException.class, () -> client.syncUserRole("user_123abc", "SUPERUSER"));
    }

    @Test
    void roleFilterBlocksNonAdminFromAdminRoutesWith403() throws Exception {
        RoleAuthorizationFilter filter = new RoleAuthorizationFilter();
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getRequestURI()).thenReturn("/immogest/admin/utilisateurs");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_mgr1", Role.GESTIONNAIRE, "Sara", null));
        when(req.getRequestDispatcher(RoleAuthorizationFilter.VIEW_403)).thenReturn(dispatcher);

        filter.doFilter(req, res, chain);

        verify(res).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(req, res);
        verify(chain, never()).doFilter(any(), any());
    }

    @Test
    void adminGetLoadsOnlyUsersPageAndAgencyChoices() throws Exception {
        AdminConsoleService service = mock(AdminConsoleService.class);
        when(service.searchUsers("user_admin", Role.ADMIN, "", "", 0)).thenReturn(new AdminConsoleService.UserPage(List.of(
                new AdminUserDto(1L, "user_1", "mgr1", "mgr@test.ma", "Alami", "Sara", null,
                        Role.GESTIONNAIRE, true, 1L, "Agence Meknes", LocalDateTime.now())
        ), 1L, 0));
        when(service.listAgencies("user_admin", Role.ADMIN)).thenReturn(List.of(
                new AgencyDto(1L, "Agence Meknes", "Meknes", "Av Hassan II", null, null)
        ));
        when(service.listPropertyTypes("user_admin", Role.ADMIN)).thenReturn(List.of(
                new PropertyTypeDto(1L, "APPARTEMENT", "Appartement")
        ));
        when(service.countAuditLogs(eq("user_admin"), eq(Role.ADMIN), any())).thenReturn(1L);
        when(service.listAuditLogs(eq("user_admin"), eq(Role.ADMIN), any(), eq(0), eq(25))).thenReturn(List.of(
                new AuditEntryDto(9L, "user_admin", "MODIFICATION", "UTILISATEUR", 1L, "role=GESTIONNAIRE", "127.0.0.1", LocalDateTime.now())
        ));

        AdminUsersServlet servlet = new AdminUsersServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getServletPath()).thenReturn("/admin/utilisateurs");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", null));
        when(req.getRequestDispatcher(AdminUsersServlet.VIEW_ADMIN)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute(eq("users"), any());
        verify(req).setAttribute(eq("agencies"), any());
        verify(service, never()).listUsers(any(), any());
        verify(service, never()).listPropertyTypes(any(), any());
        verify(service, never()).countAuditLogs(any(), any(), any());
        verify(service, never()).listAuditLogs(any(), any(), any(), anyInt(), anyInt());
        verify(dispatcher).forward(req, res);
    }

    @Test
    void referenceTabsDoNotLoadUnrelatedUserData() throws Exception {
        for (String section : List.of("agencies", "types", "audit")) {
            AdminConsoleService service = mock(AdminConsoleService.class);
            AdminUsersServlet servlet = new AdminUsersServlet(service);
            HttpServletRequest req = mock(HttpServletRequest.class);
            HttpServletResponse res = mock(HttpServletResponse.class);
            when(req.getMethod()).thenReturn("GET");
            when(req.getServletPath()).thenReturn("/admin/utilisateurs");
            when(req.getParameter("section")).thenReturn(section);
            when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                    .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", null));
            when(req.getRequestDispatcher(AdminUsersServlet.VIEW_ADMIN)).thenReturn(mock(RequestDispatcher.class));
            servlet.service(req, res);
            verify(service, never()).searchUsers(any(), any(), any(), any(), anyInt());
            if (!section.equals("agencies")) verify(service, never()).listAgencies(any(), any());
            if (!section.equals("types")) verify(service, never()).listPropertyTypes(any(), any());
            if (!section.equals("audit")) verify(service, never()).countAuditLogs(any(), any(), any());
        }
    }

    @Test
    void adminPostUpdatesRoleAndExportsAuditCsvSafely() throws Exception {
        AdminConsoleService service = mock(AdminConsoleService.class);
        when(service.updateUserRoleAndAgency(eq("user_admin"), eq(Role.ADMIN), eq(4L), eq(Role.AGENT_VISITE), eq(2L), any()))
                .thenReturn(new AdminActionOutcome(4L, true, "ok"));
        when(service.exportAuditCsv(eq("user_admin"), eq(Role.ADMIN), any(), eq(200), any()))
                .thenReturn("id,details\n1,\"'=CMD()\"\n".getBytes(StandardCharsets.UTF_8));

        AdminUsersServlet servlet = new AdminUsersServlet(service);

        HttpServletRequest postReq = mock(HttpServletRequest.class);
        HttpServletResponse postRes = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        when(postReq.getMethod()).thenReturn("POST");
        when(postReq.getServletPath()).thenReturn("/admin/utilisateurs");
        when(postReq.getContextPath()).thenReturn("/immogest");
        when(postReq.getRemoteAddr()).thenReturn("127.0.0.1");
        when(postReq.getSession(true)).thenReturn(session);
        when(postReq.getParameter("action")).thenReturn("update-role");
        when(postReq.getParameter("userId")).thenReturn("4");
        when(postReq.getParameter("role")).thenReturn("AGENT_VISITE");
        when(postReq.getParameter("agenceId")).thenReturn("2");
        when(postReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", null));

        servlet.service(postReq, postRes);

        verify(postRes).sendRedirect("/immogest/admin/utilisateurs");

        HttpServletRequest csvReq = mock(HttpServletRequest.class);
        HttpServletResponse csvRes = mock(HttpServletResponse.class);
        ByteArrayOutputStream csvOut = new ByteArrayOutputStream();
        when(csvReq.getMethod()).thenReturn("GET");
        when(csvReq.getServletPath()).thenReturn("/admin/audit/export");
        when(csvReq.getRemoteAddr()).thenReturn("127.0.0.1");
        when(csvReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", null));
        when(csvRes.getOutputStream()).thenReturn(streamOf(csvOut));

        servlet.service(csvReq, csvRes);

        verify(csvRes).setContentType("text/csv; charset=UTF-8");
        verify(csvRes).setHeader("X-Content-Type-Options", "nosniff");
        assertTrue(csvOut.toString(StandardCharsets.UTF_8).contains("'=CMD()"));
    }

    @Test
    void nonAdminCallerIsRejectedByServiceAndServletWith403() throws Exception {
        AdminConsoleService realService = new AdminConsoleService();
        assertThrows(SecurityException.class, () -> realService.listUsers("user_loc1", Role.LOCATAIRE));

        AdminUsersServlet servlet = new AdminUsersServlet(realService);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(req.getMethod()).thenReturn("GET");
        when(req.getServletPath()).thenReturn("/admin/utilisateurs");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_loc1", Role.LOCATAIRE, "Loc", null));
        when(req.getRequestDispatcher(RoleAuthorizationFilter.VIEW_403)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(res).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(dispatcher).forward(req, res);
    }

    @Test
    void adminPostCreatesAgencyAndPropertyTypeAfterValidation() throws Exception {
        AdminConsoleService service = mock(AdminConsoleService.class);
        AdminUsersServlet servlet = new AdminUsersServlet(service);

        HttpServletRequest agReq = mock(HttpServletRequest.class);
        HttpServletResponse agRes = mock(HttpServletResponse.class);
        HttpSession agSession = mock(HttpSession.class);
        when(agReq.getMethod()).thenReturn("POST");
        when(agReq.getServletPath()).thenReturn("/admin/agences");
        when(agReq.getContextPath()).thenReturn("/immogest");
        when(agReq.getRemoteAddr()).thenReturn("127.0.0.1");
        when(agReq.getSession(true)).thenReturn(agSession);
        when(agReq.getParameter("nom")).thenReturn("ImmoGest Centre");
        when(agReq.getParameter("ville")).thenReturn("Meknes");
        when(agReq.getParameter("adresse")).thenReturn("10 Av Mohammed V");
        when(agReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", null));

        servlet.service(agReq, agRes);
        verify(service).createAgency(eq("user_admin"), eq(Role.ADMIN),
                eq("ImmoGest Centre"), eq("Meknes"), eq("10 Av Mohammed V"), isNull(), isNull(), eq("127.0.0.1"));
        verify(agRes).sendRedirect("/immogest/admin/utilisateurs?section=agencies");

        HttpServletRequest typeReq = mock(HttpServletRequest.class);
        HttpServletResponse typeRes = mock(HttpServletResponse.class);
        HttpSession typeSession = mock(HttpSession.class);
        when(typeReq.getMethod()).thenReturn("POST");
        when(typeReq.getServletPath()).thenReturn("/admin/types-bien");
        when(typeReq.getContextPath()).thenReturn("/immogest");
        when(typeReq.getRemoteAddr()).thenReturn("127.0.0.1");
        when(typeReq.getSession(true)).thenReturn(typeSession);
        when(typeReq.getParameter("code")).thenReturn("appartement");
        when(typeReq.getParameter("libelle")).thenReturn("Appartement");
        when(typeReq.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", null));

        servlet.service(typeReq, typeRes);
        verify(service).createPropertyType("user_admin", Role.ADMIN, "appartement", "Appartement", "127.0.0.1");
        verify(typeRes).sendRedirect("/immogest/admin/utilisateurs?section=types");
    }

    private static ServletOutputStream streamOf(ByteArrayOutputStream out) {
        return new ServletOutputStream() {
            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setWriteListener(WriteListener writeListener) {
            }

            @Override
            public void write(int b) {
                out.write(b);
            }
        };
    }
}
