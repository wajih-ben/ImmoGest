package com.immogest.web.servlet;

import com.immogest.web.messaging.MessagingDtos.ChatMessageDto;
import com.immogest.web.messaging.MessagingDtos.ChatPageDto;
import com.immogest.web.messaging.MessagingDtos.LeaseChatSummaryDto;
import com.immogest.web.messaging.MessagingDtos.ResidenceMessageDto;
import com.immogest.web.messaging.MessagingDtos.ResidenceSummaryDto;
import com.immogest.web.messaging.MessagingJson;
import com.immogest.web.messaging.MessagingService;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.FormInputs;
import com.immogest.web.support.WebErrorSupport;
import com.immogest.web.websocket.LeaseChatEndpoint;
import com.immogest.web.websocket.ResidenceFeedEndpoint;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * F-28 / F-29 / F-26 messaging & live notification center controller.
 * Route: GET/POST /messages
 */
@WebServlet("/messages")
public class MessagingServlet extends HttpServlet {

    public static final String VIEW_MESSAGES = "/WEB-INF/jsp/messages/index.jsp";
    private static final int DEFAULT_CHAT_PAGE_SIZE = 20;

    @EJB
    private MessagingService messagingService;

    public MessagingServlet() {
    }

    public MessagingServlet(MessagingService messagingService) {
        this.messagingService = messagingService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);
        CurrentUserView user = currentUser(request);
        if (!user.authenticated()) {
            response.sendRedirect(request.getContextPath() + "/connexion");
            return;
        }

        Map<String, String> errors = new java.util.LinkedHashMap<>();
        Long selectedResId = FormInputs.longId("residenceId", request.getParameter("residenceId"), false, errors);
        Long selectedBailId = FormInputs.longId("bailId", request.getParameter("bailId"), false, errors);
        String pageParam = request.getParameter("chatPage");
        if (pageParam == null || pageParam.isBlank()) {
            pageParam = request.getParameter("page");
        }
        Integer chatPage = FormInputs.integer("chatPage", pageParam, false, 0, Integer.MAX_VALUE, errors);
        int effectivePage = chatPage == null ? 0 : chatPage;

        try {
            List<ResidenceSummaryDto> residences = messagingService.listAccessibleResidences(user.subject(), user.role());
            if (selectedResId == null && !residences.isEmpty()) {
                selectedResId = residences.get(0).id();
            }
            List<ResidenceMessageDto> residenceMessages = selectedResId == null
                    ? List.of()
                    : messagingService.listResidenceMessages(user.subject(), user.role(), selectedResId);

            List<LeaseChatSummaryDto> leases = messagingService.listAccessibleLeases(user.subject(), user.role());
            if (selectedBailId == null && !leases.isEmpty()) {
                selectedBailId = leases.get(0).bailId();
            }
            ChatPageDto chatPageDto = selectedBailId == null
                    ? new ChatPageDto(List.of(), 0L, 0, DEFAULT_CHAT_PAGE_SIZE)
                    : messagingService.listChatMessages(user.subject(), user.role(), selectedBailId, effectivePage, DEFAULT_CHAT_PAGE_SIZE);

            request.setAttribute("residences", residences);
            request.setAttribute("selectedResidenceId", selectedResId);
            request.setAttribute("residenceMessages", residenceMessages);
            request.setAttribute("canPostResidence", messagingService.canPostResidence(user.role()));

            request.setAttribute("leases", leases);
            request.setAttribute("selectedBailId", selectedBailId);
            request.setAttribute("chatPageDto", chatPageDto);
            request.getRequestDispatcher(VIEW_MESSAGES).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        CurrentUserView user = currentUser(request);
        if (!user.authenticated()) {
            response.sendError(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        String action = FormInputs.trimToNull(request.getParameter("action"));
        if (action == null) {
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        try {
            switch (action) {
                case "postResidence" -> {
                    Long resId = Long.parseLong(request.getParameter("residenceId"));
                    ResidenceMessageDto created = messagingService.postResidenceMessage(
                            user.subject(), user.role(), resId,
                            request.getParameter("titre"), request.getParameter("contenu")
                    );
                    ResidenceFeedEndpoint.broadcast(resId, MessagingJson.stringify(Map.of("type", "MESSAGE", "data", created)));
                    FlashMessages.success(request, "msg.flash.residence_posted", null);
                    response.sendRedirect(request.getContextPath() + "/messages?residenceId=" + resId);
                }
                case "ackResidence" -> {
                    Long resId = Long.parseLong(request.getParameter("residenceId"));
                    Long msgId = Long.parseLong(request.getParameter("messageId"));
                    long count = messagingService.acknowledgeResidenceMessage(user.subject(), user.role(), msgId);
                    ResidenceFeedEndpoint.broadcast(resId, MessagingJson.stringify(
                            Map.of("type", "ACK", "messageId", msgId, "nombreAccuses", count)
                    ));
                    FlashMessages.success(request, "msg.flash.ack_saved", null);
                    response.sendRedirect(request.getContextPath() + "/messages?residenceId=" + resId);
                }
                case "sendChat" -> {
                    Long bailId = Long.parseLong(request.getParameter("bailId"));
                    ChatMessageDto saved = messagingService.sendChatMessage(
                            user.subject(), user.role(), bailId, request.getParameter("contenu")
                    );
                    LeaseChatEndpoint.broadcast(bailId, MessagingJson.stringify(Map.of("type", "CHAT", "data", saved)));
                    FlashMessages.success(request, "msg.flash.chat_sent", null);
                    response.sendRedirect(request.getContextPath() + "/messages?bailId=" + bailId);
                }
                default -> response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            FlashMessages.error(request, null, ex.getMessage());
            response.sendRedirect(request.getContextPath() + "/messages");
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private static CurrentUserView currentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        if (attr instanceof CurrentUserView view) {
            return view;
        }
        return CurrentUserView.anonymous();
    }
}
