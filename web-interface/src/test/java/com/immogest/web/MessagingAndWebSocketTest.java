package com.immogest.web;

import com.immogest.web.messaging.MessagingDtos.ChatMessageDto;
import com.immogest.web.messaging.MessagingDtos.ChatPageDto;
import com.immogest.web.messaging.MessagingDtos.LeaseChatSummaryDto;
import com.immogest.web.messaging.MessagingDtos.ResidenceMessageDto;
import com.immogest.web.messaging.MessagingDtos.ResidenceSummaryDto;
import com.immogest.web.messaging.MessagingService;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.servlet.MessagingServlet;
import com.immogest.web.websocket.AuthenticatedWsConfigurator;
import com.immogest.web.websocket.LeaseChatEndpoint;
import com.immogest.web.websocket.NotificationRelayEndpoint;
import com.immogest.web.websocket.ResidenceFeedEndpoint;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.Session;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class MessagingAndWebSocketTest {

    @Test
    void messagingServletLoadsAccessibleResidenceAndPaginatedLeaseChat() throws Exception {
        MessagingService service = mock(MessagingService.class);
        when(service.listAccessibleResidences("user_mgr1", Role.GESTIONNAIRE))
                .thenReturn(List.of(new ResidenceSummaryDto(1L, "Les Iris", "Meknes", "Centre")));
        when(service.listResidenceMessages("user_mgr1", Role.GESTIONNAIRE, 1L))
                .thenReturn(List.of(new ResidenceMessageDto(10L, 1L, 2L, "Sara", "Coupure eau", "10h-12h",
                        LocalDateTime.now(), 3L, false)));
        when(service.canPostResidence(Role.GESTIONNAIRE)).thenReturn(true);
        when(service.listAccessibleLeases("user_mgr1", Role.GESTIONNAIRE))
                .thenReturn(List.of(new LeaseChatSummaryDto(5L, "BAIL-005", "APT-5", "ACTIF")));
        when(service.listChatMessages("user_mgr1", Role.GESTIONNAIRE, 5L, 0, 20))
                .thenReturn(new ChatPageDto(List.of(new ChatMessageDto(20L, 5L, 2L, "Sara", "Bonjour", false, LocalDateTime.now())),
                        1L, 0, 20));

        MessagingServlet servlet = new MessagingServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        RequestDispatcher dispatcher = mock(RequestDispatcher.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_mgr1", Role.GESTIONNAIRE, "Sara", null));
        when(req.getRequestDispatcher(MessagingServlet.VIEW_MESSAGES)).thenReturn(dispatcher);

        servlet.service(req, res);

        verify(req).setAttribute("selectedResidenceId", 1L);
        verify(req).setAttribute("selectedBailId", 5L);
        verify(dispatcher).forward(req, res);
    }

    @Test
    void messagingServletAcknowledgesResidenceMessageAndRedirects() throws Exception {
        MessagingService service = mock(MessagingService.class);
        when(service.acknowledgeResidenceMessage("user_loc1", Role.LOCATAIRE, 10L)).thenReturn(4L);

        MessagingServlet servlet = new MessagingServlet(service);
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse res = mock(HttpServletResponse.class);
        HttpSession session = mockSession();

        when(req.getMethod()).thenReturn("POST");
        when(req.getContextPath()).thenReturn("/immogest");
        when(req.getSession(true)).thenReturn(session);
        when(req.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER))
                .thenReturn(new CurrentUserView(true, "user_loc1", Role.LOCATAIRE, "Ali", null));
        when(req.getParameter("action")).thenReturn("ackResidence");
        when(req.getParameter("residenceId")).thenReturn("1");
        when(req.getParameter("messageId")).thenReturn("10");

        servlet.service(req, res);

        verify(service).acknowledgeResidenceMessage("user_loc1", Role.LOCATAIRE, 10L);
        verify(res).sendRedirect("/immogest/messages?residenceId=1");
    }

    @Test
    void webSocketEndpointsRejectAnonymousOrUnauthorizedConnections() throws Exception {
        MessagingService service = mock(MessagingService.class);
        when(service.hasResidenceAccess("user_loc1", Role.LOCATAIRE, 99L)).thenReturn(false);
        when(service.hasLeaseChatAccess("user_loc1", Role.LOCATAIRE, 77L)).thenReturn(false);

        ResidenceFeedEndpoint resEndpoint = new ResidenceFeedEndpoint(service);
        LeaseChatEndpoint chatEndpoint = new LeaseChatEndpoint(service);
        NotificationRelayEndpoint notifEndpoint = new NotificationRelayEndpoint();

        Session wsSession1 = mock(Session.class);
        EndpointConfig anonCfg = mock(EndpointConfig.class);
        when(anonCfg.getUserProperties()).thenReturn(new HashMap<>(Map.of(
                AuthenticatedWsConfigurator.USER_PROP, CurrentUserView.anonymous()
        )));
        resEndpoint.onOpen(wsSession1, anonCfg, 1L);
        verify(wsSession1).close(argThat(r -> r.getCloseCode() == CloseReason.CloseCodes.VIOLATED_POLICY));

        Session wsSession2 = mock(Session.class);
        EndpointConfig unauthCfg = mock(EndpointConfig.class);
        when(unauthCfg.getUserProperties()).thenReturn(new HashMap<>(Map.of(
                AuthenticatedWsConfigurator.USER_PROP,
                new CurrentUserView(true, "user_loc1", Role.LOCATAIRE, "Ali", null)
        )));
        chatEndpoint.onOpen(wsSession2, unauthCfg, 77L);
        verify(wsSession2).close(argThat(r -> r.getCloseCode() == CloseReason.CloseCodes.VIOLATED_POLICY));

        Session wsSession3 = mock(Session.class);
        notifEndpoint.onOpen(wsSession3, anonCfg);
        verify(wsSession3).close(argThat(r -> r.getCloseCode() == CloseReason.CloseCodes.VIOLATED_POLICY));
    }

    private static HttpSession mockSession() {
        HttpSession session = mock(HttpSession.class);
        Map<String, Object> attrs = new HashMap<>();
        doAnswer(inv -> attrs.put(inv.getArgument(0), inv.getArgument(1)))
                .when(session).setAttribute(anyString(), any());
        when(session.getAttribute(anyString())).thenAnswer(inv -> attrs.get(inv.getArgument(0)));
        return session;
    }
}
