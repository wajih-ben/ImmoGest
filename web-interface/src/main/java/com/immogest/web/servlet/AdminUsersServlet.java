package com.immogest.web.servlet;

import com.immogest.web.admin.AdminConsoleService;
import com.immogest.web.admin.AdminConsoleService.AdminActionOutcome;
import com.immogest.web.admin.AdminConsoleService.UserCreateRequest;
import com.immogest.web.admin.ClerkProvisioningException;
import com.immogest.web.security.ClerkJwtAuthenticationMechanism;
import com.immogest.web.security.CurrentUserView;
import com.immogest.web.security.Role;
import com.immogest.web.support.FlashMessages;
import com.immogest.web.support.FormInputs;
import com.immogest.web.support.WebErrorSupport;
import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;

/**
 * F-33 Clerk Administration Console (users, roles, agencies, property types)
 * and F-34 / RM-08 read-only audit consultation & CSV export, strictly restricted to ADMIN.
 */
@WebServlet(urlPatterns = {"/admin/utilisateurs", "/admin/agences", "/admin/types-bien", "/admin/audit/export"})
public class AdminUsersServlet extends HttpServlet {

    public static final String VIEW_ADMIN = "/WEB-INF/jsp/admin/users.jsp";
    private static final List<String> ALL_ROLES = List.of(
            Role.ADMIN,
            Role.GESTIONNAIRE,
            Role.AGENT_VISITE,
            Role.TECHNICIEN,
            Role.PROPRIETAIRE,
            Role.COMPTABLE,
            Role.LOCATAIRE
    );

    @EJB
    private AdminConsoleService adminService;

    public AdminUsersServlet() {
    }

    public AdminUsersServlet(AdminConsoleService adminService) {
        this.adminService = adminService;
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
        if (!user.hasRole(Role.ADMIN)) {
            WebErrorSupport.handle(request, response, new SecurityException("ADMIN role required"));
            return;
        }

        try {
            if ("/admin/audit/export".equals(request.getServletPath())) {
                byte[] csv = adminService.exportAuditCsv(user.subject(), user.role(),
                        auditFilter(request), 200, clientIp(request));
                response.setContentType("text/csv; charset=UTF-8");
                response.setHeader("Content-Disposition", "attachment; filename=\"journal-audit-immogest.csv\"");
                response.setHeader("X-Content-Type-Options", "nosniff");
                response.setContentLength(csv.length);
                response.getOutputStream().write(csv);
                return;
            }
            com.immogest.web.support.RequestPerformance.measure("admin-data", () -> { populateReferenceModel(request, user); return null; });
            com.immogest.web.support.RequestPerformance.render(request, response, VIEW_ADMIN);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        CurrentUserView user = currentUser(request);
        if (!user.authenticated()) {
            response.sendRedirect(request.getContextPath() + "/connexion");
            return;
        }
        if (!user.hasRole(Role.ADMIN)) {
            WebErrorSupport.handle(request, response, new SecurityException("ADMIN role required"));
            return;
        }

        String path = request.getServletPath();
        Map<String, String> values = new LinkedHashMap<>();
        Map<String, String> errors = new LinkedHashMap<>();

        try {
            if ("/admin/agences".equals(path)) {
                handleCreateAgency(request, response, user, values, errors);
                return;
            }
            if ("/admin/types-bien".equals(path)) {
                handleCreatePropertyType(request, response, user, values, errors);
                return;
            }
            String action = FormInputs.trimToNull(request.getParameter("action"));
            if ("update-role".equals(action)) {
                handleUpdateRole(request, response, user, values, errors);
                return;
            }
            if ("toggle-active".equals(action)) {
                handleToggleActive(request, response, user, errors);
                return;
            }
            if ("create-user".equals(action)) {
                handleCreateUser(request, response, user, values, errors);
                return;
            }
            errors.put("global", "form.error.required");
            forwardWithValidationError(request, response, user, values, errors);
        } catch (RuntimeException ex) {
            WebErrorSupport.handle(request, response, ex);
        }
    }

    private void handleCreateUser(HttpServletRequest request, HttpServletResponse response,
                                  CurrentUserView user, Map<String, String> values,
                                  Map<String, String> errors) throws ServletException, IOException {
        String login = capture(values, "login", request.getParameter("login"));
        String email = capture(values, "email", request.getParameter("email"));
        String nom = capture(values, "nom", request.getParameter("nom"));
        String prenom = capture(values, "prenom", request.getParameter("prenom"));
        String password = request.getParameter("password");
        String telephone = capture(values, "telephone", request.getParameter("telephone"));
        String role = capture(values, "role", request.getParameter("role"));
        String agenceRaw = capture(values, "agenceId", request.getParameter("agenceId"));

        String validLogin = FormInputs.requiredText("login", login, 100, errors);
        String validEmail = FormInputs.email("email", email, true, errors);
        String validNom = FormInputs.requiredText("nom", nom, 100, errors);
        String validPrenom = FormInputs.requiredText("prenom", prenom, 100, errors);
        if (password == null || password.length() < 8 || password.length() > 128) {
            errors.put("password", "admin.error.password_min");
        }
        String validTel = FormInputs.optionalText("telephone", telephone, 30, errors);
        Long agenceId = FormInputs.longId("agenceId", agenceRaw, false, errors);

        String validRole = FormInputs.trimToNull(role);
        if (validRole == null || !ALL_ROLES.contains(validRole.toUpperCase())) {
            errors.put("role", "admin.error.invalid_role");
        } else {
            validRole = validRole.toUpperCase();
        }

        if (!errors.isEmpty()) {
            forwardWithValidationError(request, response, user, values, errors);
            return;
        }

        AdminActionOutcome outcome;
        try {
            outcome = adminService.provisionUser(
                    user.subject(), user.role(),
                    new UserCreateRequest(null, validLogin, validEmail, validNom, validPrenom,
                            validTel, validRole, agenceId),
                    password,
                    clientIp(request));
        } catch (ClerkProvisioningException ex) {
            String code = ex.statusCode();
            int status = HttpServletResponse.SC_BAD_REQUEST;
            if (code.startsWith("form_password_length_too_short")) {
                errors.put("password", "admin.error.clerk_password_short");
            } else if (code.startsWith("form_password_")) {
                errors.put("password", "admin.error.clerk_password_policy");
            } else if (code.startsWith("form_identifier_exists")) {
                errors.put("email", "admin.error.clerk_identifier_exists");
            } else if (code.startsWith("form_param_format_invalid:email_address")) {
                errors.put("email", "form.error.invalid_email");
            } else if (code.startsWith("form_")) {
                errors.put("global", "admin.error.clerk_rejected");
            } else {
                errors.put("global", "admin.error.clerk_unavailable");
                status = HttpServletResponse.SC_SERVICE_UNAVAILABLE;
            }
            forwardWithValidationError(request, response, user, values, errors, status);
            return;
        }
        FlashMessages.success(request,
                outcome.clerkSynced() ? "admin.flash.user_created" : "admin.flash.user_created_local",
                null);
        response.sendRedirect(request.getContextPath() + "/admin/utilisateurs");
    }

    private void handleUpdateRole(HttpServletRequest request, HttpServletResponse response,
                                  CurrentUserView user, Map<String, String> values,
                                  Map<String, String> errors) throws ServletException, IOException {
        Long userId = FormInputs.longId("userId", request.getParameter("userId"), true, errors);
        Long agenceId = FormInputs.longId("agenceId", request.getParameter("agenceId"), false, errors);
        String roleRaw = FormInputs.trimToNull(request.getParameter("role"));
        if (roleRaw == null || !ALL_ROLES.contains(roleRaw.toUpperCase(Locale.ROOT))) {
            errors.put("role", "admin.error.invalid_role");
        }
        if (!errors.isEmpty() || userId == null || roleRaw == null) {
            forwardWithValidationError(request, response, user, values, errors);
            return;
        }

        AdminActionOutcome outcome = adminService.updateUserRoleAndAgency(
                user.subject(), user.role(), userId, roleRaw.toUpperCase(Locale.ROOT), agenceId, clientIp(request));
        if (outcome.clerkSynced()) {
            FlashMessages.success(request, "admin.flash.role_updated_synced", null);
        } else {
            FlashMessages.info(request, "admin.flash.role_updated_local", outcome.clerkStatusCode());
        }
        response.sendRedirect(request.getContextPath() + "/admin/utilisateurs");
    }

    private void handleToggleActive(HttpServletRequest request, HttpServletResponse response,
                                    CurrentUserView user, Map<String, String> errors)
            throws ServletException, IOException {
        Long userId = FormInputs.longId("userId", request.getParameter("userId"), true, errors);
        boolean actif = "true".equalsIgnoreCase(FormInputs.trimToNull(request.getParameter("actif")));
        if (!errors.isEmpty() || userId == null) {
            forwardWithValidationError(request, response, user, Map.of(), errors);
            return;
        }
        adminService.toggleUserActive(user.subject(), user.role(), userId, actif, clientIp(request));
        FlashMessages.success(request, "admin.flash.status_updated", null);
        response.sendRedirect(request.getContextPath() + "/admin/utilisateurs");
    }

    private void handleCreateAgency(HttpServletRequest request, HttpServletResponse response,
                                    CurrentUserView user, Map<String, String> values,
                                    Map<String, String> errors) throws ServletException, IOException {
        String nom = capture(values, "agencyNom", request.getParameter("nom"));
        String ville = capture(values, "agencyVille", request.getParameter("ville"));
        String adresse = capture(values, "agencyAdresse", request.getParameter("adresse"));
        String tel = capture(values, "agencyTelephone", request.getParameter("telephone"));
        String emailRaw = capture(values, "agencyEmail", request.getParameter("email"));

        String validNom = FormInputs.requiredText("agencyNom", nom, 150, errors);
        String validVille = FormInputs.requiredText("agencyVille", ville, 100, errors);
        String validAdresse = FormInputs.requiredText("agencyAdresse", adresse, 255, errors);
        String validTel = FormInputs.optionalText("agencyTelephone", tel, 30, errors);
        String validEmail = FormInputs.email("agencyEmail", emailRaw, false, errors);

        if (!errors.isEmpty()) {
            forwardWithValidationError(request, response, user, values, errors);
            return;
        }

        adminService.createAgency(user.subject(), user.role(),
                validNom, validVille, validAdresse, validTel, validEmail, clientIp(request));
        FlashMessages.success(request, "admin.flash.agency_created", null);
        response.sendRedirect(request.getContextPath() + "/admin/utilisateurs?section=agencies");
    }

    private void handleCreatePropertyType(HttpServletRequest request, HttpServletResponse response,
                                          CurrentUserView user, Map<String, String> values,
                                          Map<String, String> errors) throws ServletException, IOException {
        String code = capture(values, "typeCode", request.getParameter("code"));
        String libelle = capture(values, "typeLibelle", request.getParameter("libelle"));

        String validCode = FormInputs.requiredText("typeCode", code, 50, errors);
        if (validCode != null && !validCode.trim().toUpperCase(Locale.ROOT).matches("^[A-Z0-9_]{2,50}$")) {
            errors.put("typeCode", "admin.error.invalid_type_code");
        }
        String validLibelle = FormInputs.requiredText("typeLibelle", libelle, 100, errors);

        if (!errors.isEmpty() || validCode == null) {
            forwardWithValidationError(request, response, user, values, errors);
            return;
        }

        adminService.createPropertyType(user.subject(), user.role(), validCode, validLibelle, clientIp(request));
        FlashMessages.success(request, "admin.flash.type_created", null);
        response.sendRedirect(request.getContextPath() + "/admin/utilisateurs?section=types");
    }

    private void forwardWithValidationError(HttpServletRequest request, HttpServletResponse response,
                                            CurrentUserView user, Map<String, String> values,
                                            Map<String, String> errors) throws ServletException, IOException {
        forwardWithValidationError(request, response, user, values, errors, HttpServletResponse.SC_BAD_REQUEST);
    }

    private void forwardWithValidationError(HttpServletRequest request, HttpServletResponse response,
                                            CurrentUserView user, Map<String, String> values,
                                            Map<String, String> errors, int status) throws ServletException, IOException {
        response.setStatus(status);
        request.setAttribute("hasValidationError", Boolean.TRUE);
        request.setAttribute("adminOpenCreate", "create-user".equals(request.getParameter("action")));
        request.setAttribute("formValues", values);
        request.setAttribute("fieldErrors", errors);
        populateReferenceModel(request, user);
        com.immogest.web.support.RequestPerformance.render(request, response, VIEW_ADMIN);
    }

    private void populateReferenceModel(HttpServletRequest request, CurrentUserView user) {
        String section = request.getParameter("section");
        if ("/admin/agences".equals(request.getServletPath())) section = "agencies";
        if ("/admin/types-bien".equals(request.getServletPath())) section = "types";
        if (!List.of("users", "agencies", "types", "audit").contains(section == null ? "" : section)) section = "users";
        request.setAttribute("adminSection", section);
        if (request.getAttribute("formValues") == null) request.setAttribute("formValues", Map.of("role", Role.LOCATAIRE));
        if ("users".equals(section)) {
            String query = FormInputs.safeEcho(request.getParameter("q"));
            if (query == null) query = "";
            query = query.substring(0, Math.min(150, query.length()));
            String roleFilter = request.getParameter("filterRole");
            if (!ALL_ROLES.contains(roleFilter == null ? "" : roleFilter)) roleFilter = "";
            int page = 0;
            try { page = Integer.parseInt(request.getParameter("page")); } catch (NumberFormatException ignored) { }
            AdminConsoleService.UserPage results = adminService.searchUsers(user.subject(), user.role(), query, roleFilter, page);
            request.setAttribute("users", results.items());
            request.setAttribute("adminUserTotal", results.total());
            request.setAttribute("adminUserPage", results.page());
            request.setAttribute("adminQuery", query);
            request.setAttribute("adminRoleFilter", roleFilter);
            request.setAttribute("adminPaginationUrl", request.getContextPath() + "/admin/utilisateurs?section=users&q="
                    + URLEncoder.encode(query, StandardCharsets.UTF_8) + "&filterRole=" + roleFilter);
        }
        if ("users".equals(section) || "agencies".equals(section)) {
            request.setAttribute("agencies", adminService.listAgencies(user.subject(), user.role()));
        }
        if ("types".equals(section)) {
            request.setAttribute("propertyTypes", adminService.listPropertyTypes(user.subject(), user.role()));
        }
        if ("audit".equals(section)) {
            AdminConsoleService.AuditFilter auditFilter = auditFilter(request);
            long auditTotal = adminService.countAuditLogs(user.subject(), user.role(), auditFilter);
            int auditPage = 0;
            try { auditPage = Integer.parseInt(request.getParameter("auditPage")); }
            catch (NumberFormatException ignored) { }
            auditPage = Math.max(0, Math.min(auditPage, (int) Math.max(0, (auditTotal - 1) / 25)));
            request.setAttribute("auditLogs",
                    adminService.listAuditLogs(user.subject(), user.role(), auditFilter, auditPage, 25));
            request.setAttribute("auditTotal", auditTotal);
            request.setAttribute("auditPage", auditPage);
            request.setAttribute("auditFilter", auditFilter);
            request.setAttribute("auditExportQuery", auditQuery(auditFilter));
            String auditQuery = auditQuery(auditFilter);
            request.setAttribute("auditFilterQueryAmp",
                    auditQuery.isEmpty() ? "" : "&" + auditQuery.substring(1));
        }
        request.setAttribute("allRoles", ALL_ROLES);
    }

    private static String capture(Map<String, String> values, String key, String raw) {
        values.put(key, FormInputs.safeEcho(raw));
        return raw;
    }

    private static AdminConsoleService.AuditFilter auditFilter(HttpServletRequest request) {
        return new AdminConsoleService.AuditFilter(
                FormInputs.trimToNull(request.getParameter("auditUser")),
                FormInputs.trimToNull(request.getParameter("auditAction")),
                FormInputs.trimToNull(request.getParameter("auditEntite")),
                parseDate(request.getParameter("auditFrom")),
                parseDate(request.getParameter("auditTo")));
    }

    private static LocalDate parseDate(String raw) {
        String value = FormInputs.trimToNull(raw);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }

    private static String auditQuery(AdminConsoleService.AuditFilter filter) {
        StringBuilder query = new StringBuilder();
        appendQuery(query, "auditUser", filter.utilisateur());
        appendQuery(query, "auditAction", filter.action());
        appendQuery(query, "auditEntite", filter.entite());
        appendQuery(query, "auditFrom", filter.from() != null ? filter.from().toString() : null);
        appendQuery(query, "auditTo", filter.to() != null ? filter.to().toString() : null);
        return query.toString();
    }

    private static void appendQuery(StringBuilder query, String name, String value) {
        if (value == null || value.isBlank()) {
            return;
        }
        query.append(query.isEmpty() ? '?' : '&')
                .append(name).append('=')
                .append(URLEncoder.encode(value, StandardCharsets.UTF_8));
    }

    private static String clientIp(HttpServletRequest request) {
        // X-Forwarded-For falsifiable : meme regle que la gateway et le filtre
        // d'audit RM-08, seule l'adresse distante reelle est journalisee.
        return request.getRemoteAddr();
    }

    private static CurrentUserView currentUser(HttpServletRequest request) {
        Object attr = request.getAttribute(ClerkJwtAuthenticationMechanism.REQUEST_ATTR_CURRENT_USER);
        if (attr instanceof CurrentUserView view) {
            return view;
        }
        return CurrentUserView.anonymous();
    }
}
