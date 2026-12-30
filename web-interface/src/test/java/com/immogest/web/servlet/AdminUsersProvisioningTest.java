package com.immogest.web.servlet;

import com.immogest.web.admin.AdminConsoleService;
import com.immogest.web.admin.ClerkProvisioningException;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminUsersProvisioningTest {
    @Test
    void rejectedClerkPasswordReturnsToTheFormInsteadOfA500() throws Exception {
        AdminConsoleService service = mock(AdminConsoleService.class);
        when(service.provisionUser(anyString(), anyString(), any(), anyString(), anyString()))
                .thenThrow(new ClerkProvisioningException("form_password_length_too_short:password"));
        when(service.searchUsers(anyString(), anyString(), anyString(), anyString(), eq(0)))
                .thenReturn(new AdminConsoleService.UserPage(List.of(), 0, 0));
        when(service.listAgencies(anyString(), anyString())).thenReturn(List.of());

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpServletResponse response = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);
        when(request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_admin", Role.ADMIN, "Admin", "admin@example.com"));
        when(request.getServletPath()).thenReturn("/admin/utilisateurs");
        when(request.getContextPath()).thenReturn("/immogest");
        when(request.getRemoteAddr()).thenReturn("127.0.0.1");
        when(request.getRequestDispatcher(AdminUsersServlet.VIEW_ADMIN)).thenReturn(dispatcher);
        Map<String, String> params = Map.of(
                "action", "create-user", "login", "new_user", "email", "new@example.com",
                "nom", "User", "prenom", "New", "password", "locally-valid-password",
                "role", Role.LOCATAIRE);
        when(request.getParameter(anyString())).thenAnswer(call -> params.get(call.getArgument(0)));

        new AdminUsersServlet(service).doPost(request, response);

        verify(response).setStatus(HttpServletResponse.SC_BAD_REQUEST);
        verify(request).setAttribute(eq("fieldErrors"), org.mockito.ArgumentMatchers.argThat((Map<?, ?> errors) ->
                "admin.error.clerk_password_short".equals(errors.get("password"))));
        verify(dispatcher).forward(request, response);
    }
}
