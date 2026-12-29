package com.immogest.web.servlet;

import com.immogest.core.dto.VisitCreateRequest;
import com.immogest.core.dto.VisitDto;
import com.immogest.core.dto.VisitSlotDto;
import com.immogest.core.ejb.VisitSchedulingService;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.FormInputs;
import com.immogest.web.support.UiReferenceService;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * F-06 / F-08 / RM-06 agent visit scheduling controller.
 * Routes: GET/POST /agent/visites, POST /agent/visites/{id}/creneau|annulation|compte-rendu
 */
@WebServlet(urlPatterns = {"/agent/visites", "/agent/visites/*"})
public class VisitSchedulingServlet extends HttpServlet {

    public static final String VIEW_PLANNING = "/WEB-INF/jsp/agent/visites.jsp";
    public static final int DAILY_VISIT_LIMIT = 10;
    private static final Set<String> COUNTED_STATUSES = Set.of("PLANIFIEE", "CONFIRMEE", "TERMINEE");

    @EJB
    private VisitSchedulingService visitService;

    @EJB
    private UiReferenceService references;

    public VisitSchedulingServlet() {
    }

    public VisitSchedulingServlet(VisitSchedulingService visitService) {
        this.visitService = visitService;
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        FlashMessages.consume(request);

        Map<String, String> errors = new LinkedHashMap<>();
        LocalDate day = parseDayOrToday(request.getParameter("day"), errors);
        Long propertyFilterId = FormInputs.longId("propertyBienId", request.getParameter("propertyBienId"), false, errors);

        if (!errors.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            request.setAttribute("selectedDay", LocalDate.now().toString());
            request.setAttribute("fieldErrors", errors);
            request.setAttribute("hasValidationError", Boolean.TRUE);
            request.setAttribute("visits", List.of());
            request.setAttribute("dailyCount", 0L);
            request.setAttribute("dailyLimit", DAILY_VISIT_LIMIT);
            request.setAttribute("formValues", defaultCreateValues(LocalDate.now()));
            loadChoices(request);
            request.getRequestDispatcher(VIEW_PLANNING).forward(request, response);
            return;
        }

        try {
            loadScheduleAttributes(request, day, propertyFilterId);
            request.setAttribute("fieldErrors", Map.of());
            request.setAttribute("formValues", defaultCreateValues(day));
            request.getRequestDispatcher(VIEW_PLANNING).forward(request, response);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        String path = request.getPathInfo();
        if (path == null || path.isBlank() || "/".equals(path)) {
            handleCreate(request, response);
            return;
        }

        ParsedVisitAction action = parseActionPath(path);
        if (action == null) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        switch (action.action()) {
            case "creneau" -> handleReschedule(request, response, action.visitId());
            case "annulation" -> handleCancel(request, response, action.visitId());
            case "compte-rendu" -> handleComplete(request, response, action.visitId());
            default -> response.sendError(HttpServletResponse.SC_NOT_FOUND);
        }
    }

    private void handleCreate(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        String bienIdRaw = capture(values, "bienId", request.getParameter("bienId"));
        String candidatIdRaw = capture(values, "candidatId", request.getParameter("candidatId"));
        String dayRaw = capture(values, "day", request.getParameter("day"));
        String startRaw = capture(values, "startTime", request.getParameter("startTime"));
        String endRaw = capture(values, "endTime", request.getParameter("endTime"));

        Long bienId = FormInputs.longId("bienId", bienIdRaw, true, errors);
        Long candidatId = FormInputs.longId("candidatId", candidatIdRaw, true, errors);
        LocalDate day = FormInputs.localDate("day", dayRaw, true, errors);
        LocalTime startTime = parseTime("startTime", startRaw, errors);
        LocalTime endTime = parseTime("endTime", endRaw, errors);

        if (startTime != null && endTime != null && !endTime.isAfter(startTime)) {
            errors.put("endTime", "visit.error.time_order");
        }

        LocalDate viewDay = day != null ? day : LocalDate.now();
        if (!errors.isEmpty()) {
            forwardWithError(request, response, viewDay, values, errors, null);
            return;
        }

        try {
            LocalDateTime start = LocalDateTime.of(day, startTime);
            LocalDateTime end = LocalDateTime.of(day, endTime);
            VisitDto created = visitService.schedule(new VisitCreateRequest(bienId, candidatId, start, end));
            FlashMessages.success(request, "visit.flash.created", null);
            response.sendRedirect(request.getContextPath() + "/agent/visites?day=" + day);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardWithError(request, response, viewDay, values, errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleReschedule(HttpServletRequest request, HttpServletResponse response, long visitId)
            throws ServletException, IOException {
        Map<String, String> errors = new LinkedHashMap<>();
        LocalDate day = FormInputs.localDate("day", request.getParameter("day"), true, errors);
        LocalTime startTime = parseTime("startTime", request.getParameter("startTime"), errors);
        LocalTime endTime = parseTime("endTime", request.getParameter("endTime"), errors);
        if (startTime != null && endTime != null && !endTime.isAfter(startTime)) {
            errors.put("endTime", "visit.error.time_order");
        }

        LocalDate viewDay = day != null ? day : LocalDate.now();
        if (!errors.isEmpty()) {
            forwardWithError(request, response, viewDay, defaultCreateValues(viewDay), errors, null);
            return;
        }

        try {
            visitService.reschedule(visitId, LocalDateTime.of(day, startTime), LocalDateTime.of(day, endTime));
            FlashMessages.success(request, "visit.flash.rescheduled", null);
            response.sendRedirect(request.getContextPath() + "/agent/visites?day=" + day);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardWithError(request, response, viewDay, defaultCreateValues(viewDay), errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleCancel(HttpServletRequest request, HttpServletResponse response, long visitId)
            throws ServletException, IOException {
        LocalDate viewDay = parseDayOrToday(request.getParameter("day"), new LinkedHashMap<>());
        try {
            visitService.cancel(visitId);
            FlashMessages.success(request, "visit.flash.cancelled", null);
            response.sendRedirect(request.getContextPath() + "/agent/visites?day=" + viewDay);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardWithError(request, response, viewDay, defaultCreateValues(viewDay), Map.of(), ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleComplete(HttpServletRequest request, HttpServletResponse response, long visitId)
            throws ServletException, IOException {
        LocalDate viewDay = parseDayOrToday(request.getParameter("day"), new LinkedHashMap<>());
        Map<String, String> errors = new LinkedHashMap<>();
        String report = FormInputs.requiredText("compteRendu", request.getParameter("compteRendu"), 5000, errors);
        if (!errors.isEmpty()) {
            forwardWithError(request, response, viewDay, defaultCreateValues(viewDay), errors, null);
            return;
        }

        try {
            visitService.complete(visitId, report);
            FlashMessages.success(request, "visit.flash.completed", null);
            response.sendRedirect(request.getContextPath() + "/agent/visites?day=" + viewDay);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            forwardWithError(request, response, viewDay, defaultCreateValues(viewDay), errors, ex.getMessage());
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void loadScheduleAttributes(HttpServletRequest request, LocalDate day, Long propertyFilterId) {
        List<VisitDto> visits = visitService.dailySchedule(day);
        long activeCount = visits.stream().filter(v -> COUNTED_STATUSES.contains(v.statut())).count();
        request.setAttribute("selectedDay", day.toString());
        request.setAttribute("visits", visits);
        request.setAttribute("dailyCount", activeCount);
        request.setAttribute("dailyLimit", DAILY_VISIT_LIMIT);
        loadChoices(request);
        if (propertyFilterId != null) {
            List<VisitSlotDto> slots = visitService.propertySchedule(propertyFilterId, day);
            request.setAttribute("propertyBienId", propertyFilterId.toString());
            if (references != null) {
                request.setAttribute("propertyFilterLabel", references.properties().stream()
                        .filter(choice -> choice.id() == propertyFilterId)
                        .map(UiReferenceService.Choice::label).findFirst().orElse("Bien"));
            }
            request.setAttribute("propertySlots", slots);
        }
    }

    private void loadChoices(HttpServletRequest request) {
        if (references == null) return;
        var properties = references.properties();
        var candidates = references.candidates();
        request.setAttribute("propertyChoices", properties);
        request.setAttribute("availablePropertyChoices", references.availableProperties());
        request.setAttribute("candidateChoices", candidates);
        request.setAttribute("propertyLabels", properties.stream().collect(java.util.stream.Collectors.toMap(
                UiReferenceService.Choice::id, UiReferenceService.Choice::label)));
        request.setAttribute("candidateLabels", candidates.stream().collect(java.util.stream.Collectors.toMap(
                UiReferenceService.Choice::id, UiReferenceService.Choice::label)));
    }

    private void forwardWithError(HttpServletRequest request, HttpServletResponse response,
                                  LocalDate viewDay, Map<String, String> formValues,
                                  Map<String, String> errors, String errorDetail)
            throws ServletException, IOException {
        try {
            loadScheduleAttributes(request, viewDay, null);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
            return;
        }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        request.setAttribute("formValues", formValues);
        request.setAttribute("fieldErrors", errors);
        request.setAttribute("hasValidationError", Boolean.TRUE);
        if (errorDetail != null && !errorDetail.isBlank()) {
            request.setAttribute("formErrorDetail", errorDetail);
        }
        request.getRequestDispatcher(VIEW_PLANNING).forward(request, response);
    }

    private static Map<String, String> defaultCreateValues(LocalDate day) {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("day", day.toString());
        map.put("startTime", "10:00");
        map.put("endTime", "10:45");
        return map;
    }

    private static LocalDate parseDayOrToday(String raw, Map<String, String> errors) {
        String trimmed = FormInputs.trimToNull(raw);
        if (trimmed == null) {
            return LocalDate.now();
        }
        LocalDate parsed = FormInputs.localDate("day", trimmed, true, errors);
        return parsed == null ? LocalDate.now() : parsed;
    }

    private static LocalTime parseTime(String field, String raw, Map<String, String> errors) {
        String trimmed = FormInputs.trimToNull(raw);
        if (trimmed == null) {
            errors.put(field, "form.error.required");
            return null;
        }
        try {
            return LocalTime.parse(trimmed);
        } catch (DateTimeParseException ex) {
            errors.put(field, "visit.error.invalid_time");
            return null;
        }
    }

    private static String capture(Map<String, String> values, String key, String raw) {
        String safe = raw == null ? "" : raw.trim();
        values.put(key, safe);
        return raw;
    }

    record ParsedVisitAction(long visitId, String action) {
    }

    static ParsedVisitAction parseActionPath(String pathInfo) {
        if (pathInfo == null || pathInfo.isBlank()) {
            return null;
        }
        String[] segments = pathInfo.replaceAll("^/+|/+$", "").split("/");
        if (segments.length != 2) {
            return null;
        }
        try {
            long visitId = Long.parseLong(segments[0]);
            if (visitId <= 0) {
                return null;
            }
            return new ParsedVisitAction(visitId, segments[1]);
        } catch (NumberFormatException ex) {
            return null;
        }
    }
}
