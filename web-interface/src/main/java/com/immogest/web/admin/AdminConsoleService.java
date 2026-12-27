package com.immogest.web.admin;

import com.immogest.core.audit.AuditTrailService;
import com.immogest.web.security.Role;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * F-33 (users, roles, agencies, property types + Clerk sync) and F-34 / RM-08 read-only
 * audit inspection & export, backed by immogest_core parameterized SQL.
 */
@Stateless
@RolesAllowed(Role.ADMIN)
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class AdminConsoleService {

    public record AdminUserDto(
            long id,
            String clerkId,
            String login,
            String email,
            String nom,
            String prenom,
            String telephone,
            String role,
            boolean actif,
            Long agenceId,
            String agenceNom,
            LocalDateTime createdAt
    ) {
    }

    public record AgencyDto(
            long id,
            String nom,
            String ville,
            String adresse,
            String telephone,
            String email
    ) {
    }

    public record PropertyTypeDto(long id, String code, String libelle) {
    }

    public record AuditEntryDto(
            long id,
            String utilisateurLogin,
            String action,
            String entite,
            Long entiteId,
            String details,
            String adresseIp,
            LocalDateTime dateAction
    ) {
    }

    /** F-34 : filtres de consultation du journal, tous optionnels. */
    public record AuditFilter(
            String utilisateur,
            String action,
            String entite,
            LocalDate from,
            LocalDate to
    ) {
        public static AuditFilter none() {
            return new AuditFilter(null, null, null, null, null);
        }
    }

    public record UserCreateRequest(
            String clerkId,
            String login,
            String email,
            String nom,
            String prenom,
            String telephone,
            String role,
            Long agenceId
    ) {
    }

    public record AdminActionOutcome(long entityId, boolean clerkSynced, String clerkStatusCode) {
    }

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    private final ClerkAdminClient clerkClient;

    @EJB
    private AuditTrailService auditTrail;

    public AdminConsoleService() {
        this(new ClerkAdminClient());
    }

    AdminConsoleService(EntityManager entityManager, ClerkAdminClient clerkClient) {
        this.entityManager = entityManager;
        this.clerkClient = clerkClient;
    }

    AdminConsoleService(EntityManager entityManager, ClerkAdminClient clerkClient,
                        AuditTrailService auditTrail) {
        this.entityManager = entityManager;
        this.clerkClient = clerkClient;
        this.auditTrail = auditTrail;
    }

    private AdminConsoleService(ClerkAdminClient clerkClient) {
        this.clerkClient = clerkClient;
    }

    public List<AdminUserDto> listUsers(String actorSubject, String actorRole) {
        requireAdmin(actorSubject, actorRole);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT u.id, u.clerk_id, u.login, u.email, u.nom, u.prenom,
                       u.telephone, u.role, u.actif, u.agence_id, a.nom, u.created_at
                FROM utilisateur u
                LEFT JOIN agence a ON a.id = u.agence_id
                ORDER BY u.created_at DESC, u.id DESC
                """).getResultList();
        return rows.stream()
                .map(r -> new AdminUserDto(
                        ((Number) r[0]).longValue(),
                        str(r[1]),
                        str(r[2]),
                        str(r[3]),
                        str(r[4]),
                        str(r[5]),
                        str(r[6]),
                        str(r[7]),
                        Boolean.TRUE.equals(r[8]),
                        r[9] instanceof Number n ? n.longValue() : null,
                        str(r[10]),
                        toDateTime(r[11])
                ))
                .toList();
    }

    public record UserPage(List<AdminUserDto> items, long total, int page) {}

    /** Search, count and page in PostgreSQL; only the displayed rows cross the network. */
    public UserPage searchUsers(String actorSubject, String actorRole, String search, String role, int page) {
        requireAdmin(actorSubject, actorRole);
        String query = search == null ? "" : search.strip().toLowerCase(Locale.ROOT);
        if (query.length() > 150) query = query.substring(0, 150);
        String roleFilter = role == null ? "" : role;
        if (!roleFilter.isEmpty() && !Role.ALL.contains(roleFilter)) throw new IllegalArgumentException("Invalid role filter");
        String where = " WHERE (:role = '' OR u.role = :role) AND (:search = '' OR "
                + "POSITION(:search IN LOWER(CONCAT_WS(' ', u.prenom, u.nom, u.login, u.email))) > 0) ";
        long total = ((Number) entityManager.createNativeQuery("SELECT COUNT(*) FROM utilisateur u" + where)
                .setParameter("role", roleFilter).setParameter("search", query).getSingleResult()).longValue();
        int selectedPage = (int) Math.max(0, Math.min(page, Math.max(0, (total - 1) / 10)));
        if (total == 0) return new UserPage(List.of(), 0, 0);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT u.id, u.clerk_id, u.login, u.email, u.nom, u.prenom,
                       u.telephone, u.role, u.actif, u.agence_id, a.nom, u.created_at
                FROM utilisateur u LEFT JOIN agence a ON a.id = u.agence_id
                """ + where + " ORDER BY u.created_at DESC, u.id DESC")
                .setParameter("role", roleFilter).setParameter("search", query)
                .setFirstResult(selectedPage * 10).setMaxResults(10).getResultList();
        return new UserPage(rows.stream().map(r -> new AdminUserDto(
                ((Number) r[0]).longValue(), str(r[1]), str(r[2]), str(r[3]), str(r[4]), str(r[5]),
                str(r[6]), str(r[7]), Boolean.TRUE.equals(r[8]), r[9] instanceof Number n ? n.longValue() : null,
                str(r[10]), toDateTime(r[11]))).toList(), total, selectedPage);
    }

    public List<AgencyDto> listAgencies(String actorSubject, String actorRole) {
        requireAdmin(actorSubject, actorRole);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT id, nom, ville, adresse, telephone, email
                FROM agence
                ORDER BY nom ASC, id ASC
                """).getResultList();
        return rows.stream()
                .map(r -> new AgencyDto(
                        ((Number) r[0]).longValue(),
                        str(r[1]),
                        str(r[2]),
                        str(r[3]),
                        str(r[4]),
                        str(r[5])
                ))
                .toList();
    }

    public List<PropertyTypeDto> listPropertyTypes(String actorSubject, String actorRole) {
        requireAdmin(actorSubject, actorRole);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT id, code, libelle
                FROM type_bien
                ORDER BY code ASC, id ASC
                """).getResultList();
        return rows.stream()
                .map(r -> new PropertyTypeDto(
                        ((Number) r[0]).longValue(),
                        str(r[1]),
                        str(r[2])
                ))
                .toList();
    }

    public List<AuditEntryDto> listAuditLogs(String actorSubject, String actorRole, int limit) {
        return listAuditLogs(actorSubject, actorRole, AuditFilter.none(), 0, limit);
    }

    /** F-34 : consultation filtree et paginee, ADMIN uniquement. */
    public List<AuditEntryDto> listAuditLogs(String actorSubject, String actorRole,
                                             AuditFilter filter, int page, int pageSize) {
        requireAdmin(actorSubject, actorRole);
        int cappedSize = Math.max(1, Math.min(pageSize, 200));
        int cappedPage = Math.max(0, page);
        List<Object> params = new ArrayList<>();
        String where = auditWhere(filter, params);
        var query = entityManager.createNativeQuery(
                "SELECT id, utilisateur_login, action, entite, entite_id, details, adresse_ip, date_action "
                        + "FROM journal_audit " + where
                        + "ORDER BY date_action DESC, id DESC");
        for (int i = 0; i < params.size(); i++) {
            query.setParameter(i + 1, params.get(i));
        }
        @SuppressWarnings("unchecked")
        List<Object[]> rows = query.setFirstResult(cappedPage * cappedSize)
                .setMaxResults(cappedSize).getResultList();
        return rows.stream()
                .map(r -> new AuditEntryDto(
                        ((Number) r[0]).longValue(),
                        str(r[1]),
                        str(r[2]),
                        str(r[3]),
                        r[4] instanceof Number n ? n.longValue() : null,
                        str(r[5]),
                        str(r[6]),
                        toDateTime(r[7])
                ))
                .toList();
    }

    public long countAuditLogs(String actorSubject, String actorRole, AuditFilter filter) {
        requireAdmin(actorSubject, actorRole);
        List<Object> params = new ArrayList<>();
        String where = auditWhere(filter, params);
        var query = entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM journal_audit " + where);
        for (int i = 0; i < params.size(); i++) {
            query.setParameter(i + 1, params.get(i));
        }
        return ((Number) query.getSingleResult()).longValue();
    }

    private static String auditWhere(AuditFilter filter, List<Object> params) {
        if (filter == null) {
            return "";
        }
        if (filter.from() != null && filter.to() != null && filter.from().isAfter(filter.to())) {
            throw new IllegalArgumentException("Audit period start after end");
        }
        List<String> clauses = new ArrayList<>();
        if (filter.utilisateur() != null && !filter.utilisateur().isBlank()) {
            clauses.add("utilisateur_login ILIKE ?");
            params.add("%" + filter.utilisateur().trim() + "%");
        }
        if (filter.action() != null && !filter.action().isBlank()) {
            clauses.add("action = ?");
            params.add(filter.action().trim().toUpperCase(Locale.ROOT));
        }
        if (filter.entite() != null && !filter.entite().isBlank()) {
            clauses.add("entite = ?");
            params.add(filter.entite().trim().toUpperCase(Locale.ROOT));
        }
        if (filter.from() != null) {
            clauses.add("date_action >= ?");
            params.add(Timestamp.valueOf(filter.from().atStartOfDay()));
        }
        if (filter.to() != null) {
            clauses.add("date_action < ?");
            params.add(Timestamp.valueOf(filter.to().plusDays(1).atStartOfDay()));
        }
        return clauses.isEmpty() ? "" : "WHERE " + String.join(" AND ", clauses) + " ";
    }

    public byte[] exportAuditCsv(String actorSubject, String actorRole, int limit, String actorIp) {
        return exportAuditCsv(actorSubject, actorRole, AuditFilter.none(), limit, actorIp);
    }

    public byte[] exportAuditCsv(String actorSubject, String actorRole, AuditFilter filter,
                                 int limit, String actorIp) {
        List<AuditEntryDto> entries = listAuditLogs(actorSubject, actorRole, filter, 0, limit);
        insertAudit(actorSubject, "LECTURE", "JOURNAL_AUDIT", null,
                "Export CSV journal_audit (" + entries.size() + " lignes)", actorIp);

        StringBuilder sb = new StringBuilder();
        sb.append("id,date_action,utilisateur_login,action,entite,entite_id,adresse_ip,details\n");
        for (AuditEntryDto entry : entries) {
            sb.append(entry.id()).append(',')
                    .append(csvCell(entry.dateAction() != null ? entry.dateAction().toString() : "")).append(',')
                    .append(csvCell(entry.utilisateurLogin())).append(',')
                    .append(csvCell(entry.action())).append(',')
                    .append(csvCell(entry.entite())).append(',')
                    .append(entry.entiteId() != null ? entry.entiteId() : "").append(',')
                    .append(csvCell(entry.adresseIp())).append(',')
                    .append(csvCell(entry.details())).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    public AdminActionOutcome createUser(String actorSubject, String actorRole,
                                           UserCreateRequest req, String actorIp) {
        requireAdmin(actorSubject, actorRole);
        if (req == null) {
            throw new IllegalArgumentException("User payload required");
        }
        String normalizedRole = normalizeRoleOrThrow(req.role());
        // Defense in depth (0.74): the servlet validates too, but the service
        // must never trust its caller with blank or oversized identity fields.
        requireText(req.login(), "login", 100);
        requireEmail(req.email(), "email");
        requireText(req.nom(), "nom", 100);
        requireText(req.prenom(), "prenom", 100);
        optionalText(req.telephone(), "telephone", 30);
        optionalText(req.clerkId(), "clerkId", 100);
        if (req.agenceId() != null && !agencyExists(req.agenceId())) {
            throw new EntityNotFoundException("Agency not found");
        }

        Number duplicateCount = (Number) entityManager.createNativeQuery("""
                SELECT COUNT(*) FROM utilisateur
                WHERE LOWER(login) = LOWER(:login)
                   OR LOWER(email) = LOWER(:email)
                   OR (:kid IS NOT NULL AND clerk_id = :kid)
                """)
                .setParameter("login", req.login())
                .setParameter("email", req.email())
                .setParameter("kid", req.clerkId())
                .getSingleResult();
        if (duplicateCount != null && duplicateCount.longValue() > 0) {
            throw new IllegalStateException("A user with this login, email or Clerk ID already exists");
        }

        Number id = (Number) entityManager.createNativeQuery("""
                INSERT INTO utilisateur (clerk_id, login, email, nom, prenom, telephone, role, actif, agence_id)
                VALUES (:kid, :login, :email, :nom, :prenom, :tel, :role, TRUE, :agenceId)
                RETURNING id
                """)
                .setParameter("kid", req.clerkId())
                .setParameter("login", req.login())
                .setParameter("email", req.email())
                .setParameter("nom", req.nom())
                .setParameter("prenom", req.prenom())
                .setParameter("tel", req.telephone())
                .setParameter("role", normalizedRole)
                .setParameter("agenceId", req.agenceId())
                .getSingleResult();
        long userId = id.longValue();

        ClerkAdminClient.SyncResult sync = clerkClient.syncUserRole(req.clerkId(), normalizedRole);
        insertAudit(actorSubject, "CREATION", "UTILISATEUR", userId,
                "role=" + normalizedRole + ", clerkSync=" + sync.statusCode(), actorIp);
        return new AdminActionOutcome(userId, sync.synced(), sync.statusCode());
    }

    /**
     * F-33 provisioning (0.76): creates the Clerk account (role already in
     * public_metadata) and the local utilisateur row carrying its clerk_id.
     * If the local insert fails, the just-created Clerk account is deleted
     * as compensation so the two sides never drift apart silently. The
     * password transits once to Clerk and is never stored or audited.
     */
    public AdminActionOutcome provisionUser(String actorSubject, String actorRole,
                                            UserCreateRequest req, String password,
                                            String actorIp) {
        requireAdmin(actorSubject, actorRole);
        if (req == null) {
            throw new IllegalArgumentException("User payload required");
        }
        String normalizedRole = normalizeRoleOrThrow(req.role());
        requireText(req.login(), "login", 100);
        requireEmail(req.email(), "email");
        requireText(req.nom(), "nom", 100);
        requireText(req.prenom(), "prenom", 100);
        ClerkAdminClient.CreatedUser created = clerkClient.createUser(
                req.email(), req.prenom(), req.nom(), password, normalizedRole);
        if (!created.created()) {
            throw new IllegalStateException("Clerk account creation failed: "
                    + created.statusCode());
        }
        try {
            return createUser(actorSubject, actorRole,
                    new UserCreateRequest(created.clerkId(), req.login(), req.email(),
                            req.nom(), req.prenom(), req.telephone(), normalizedRole,
                            req.agenceId()),
                    actorIp);
        } catch (RuntimeException ex) {
            clerkClient.deleteUser(created.clerkId());
            throw ex;
        }
    }

    /**
     * Removes a provisioned account on both sides: Clerk first (a failure
     * there keeps the local row, so nothing is half-deleted), then the local
     * row, audited. An administrator can never deprovision themselves.
     */
    public void deprovisionUser(String actorSubject, String actorRole, long userId,
                                String actorIp) {
        requireAdmin(actorSubject, actorRole);
        if (userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }
        Object[] existing = findUserTarget(userId);
        String targetClerkId = str(existing[0]);
        if (Objects.equals(actorSubject, targetClerkId)) {
            throw new IllegalStateException("An administrator cannot delete their own account");
        }
        if (targetClerkId != null && !targetClerkId.isBlank()) {
            ClerkAdminClient.SyncResult deleted = clerkClient.deleteUser(targetClerkId);
            if (!deleted.synced()) {
                throw new IllegalStateException("Clerk account deletion failed: "
                        + deleted.statusCode());
            }
        }
        entityManager.createNativeQuery("DELETE FROM utilisateur WHERE id = :id")
                .setParameter("id", userId)
                .executeUpdate();
        insertAudit(actorSubject, "SUPPRESSION", "UTILISATEUR", userId,
                "deprovisioned", actorIp);
    }

    public AdminActionOutcome updateUserRoleAndAgency(String actorSubject, String actorRole,
                                                      long userId, String newRoleRaw, Long agenceId,
                                                      String actorIp) {
        requireAdmin(actorSubject, actorRole);
        if (userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }
        String newRole = normalizeRoleOrThrow(newRoleRaw);
        if (agenceId != null && !agencyExists(agenceId)) {
            throw new EntityNotFoundException("Agency not found");
        }

        Object[] existing = findUserTarget(userId);
        String targetClerkId = str(existing[0]);
        if (Objects.equals(actorSubject, targetClerkId) && !Role.ADMIN.equals(newRole)) {
            throw new IllegalStateException("An administrator cannot revoke their own ADMIN role");
        }

        entityManager.createNativeQuery("""
                UPDATE utilisateur
                SET role = :role, agence_id = :agenceId
                WHERE id = :id
                """)
                .setParameter("role", newRole)
                .setParameter("agenceId", agenceId)
                .setParameter("id", userId)
                .executeUpdate();

        ClerkAdminClient.SyncResult sync = clerkClient.syncUserRole(targetClerkId, newRole);
        insertAudit(actorSubject, "MODIFICATION", "UTILISATEUR", userId,
                "role=" + newRole + ", agenceId=" + agenceId + ", clerkSync=" + sync.statusCode(), actorIp);
        return new AdminActionOutcome(userId, sync.synced(), sync.statusCode());
    }

    public void toggleUserActive(String actorSubject, String actorRole, long userId, boolean actif, String actorIp) {
        requireAdmin(actorSubject, actorRole);
        if (userId <= 0) {
            throw new IllegalArgumentException("Invalid user ID");
        }
        Object[] existing = findUserTarget(userId);
        String targetClerkId = str(existing[0]);
        if (Objects.equals(actorSubject, targetClerkId) && !actif) {
            throw new IllegalStateException("An administrator cannot deactivate their own account");
        }

        entityManager.createNativeQuery("UPDATE utilisateur SET actif = :actif WHERE id = :id")
                .setParameter("actif", actif)
                .setParameter("id", userId)
                .executeUpdate();

        // 0.77: local actif is the authoritative barrier (ActiveAccountFilter
        // rejects even a valid Clerk JWT); ban/unban on Clerk additionally
        // cuts sign-in and revokes sessions. A Clerk failure never reopens
        // local access, it is only reported in the audit trail.
        ClerkAdminClient.SyncResult banSync = clerkClient.setUserBanned(targetClerkId, !actif);
        insertAudit(actorSubject, "MODIFICATION", "UTILISATEUR", userId,
                "actif=" + actif + ", clerkBan=" + banSync.statusCode(), actorIp);
    }

    public long createAgency(String actorSubject, String actorRole, String nom, String ville,
                             String adresse, String telephone, String email, String actorIp) {
        requireAdmin(actorSubject, actorRole);
        requireText(nom, "nom", 150);
        requireText(ville, "ville", 100);
        requireText(adresse, "adresse", 255);
        optionalText(telephone, "telephone", 30);
        if (email != null && !email.isBlank()) {
            requireEmail(email, "email");
        }
        Number id = (Number) entityManager.createNativeQuery("""
                INSERT INTO agence (nom, ville, adresse, telephone, email)
                VALUES (:nom, :ville, :adresse, :tel, :email)
                RETURNING id
                """)
                .setParameter("nom", nom)
                .setParameter("ville", ville)
                .setParameter("adresse", adresse)
                .setParameter("tel", telephone)
                .setParameter("email", email)
                .getSingleResult();
        long agencyId = id.longValue();
        insertAudit(actorSubject, "CREATION", "AGENCE", agencyId, nom + " (" + ville + ")", actorIp);
        return agencyId;
    }

    public long createPropertyType(String actorSubject, String actorRole,
                                   String codeRaw, String libelle, String actorIp) {
        requireAdmin(actorSubject, actorRole);
        requireText(libelle, "libelle", 100);
        String code = codeRaw == null ? "" : codeRaw.trim().toUpperCase(Locale.ROOT);
        if (!code.matches("^[A-Z0-9_]{2,50}$")) {
            throw new IllegalArgumentException("Property type code must match [A-Z0-9_]{2,50}");
        }
        Number existing = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM type_bien WHERE UPPER(code) = :code")
                .setParameter("code", code)
                .getSingleResult();
        if (existing != null && existing.longValue() > 0) {
            throw new IllegalStateException("Property type code already exists");
        }

        Number id = (Number) entityManager.createNativeQuery("""
                INSERT INTO type_bien (code, libelle)
                VALUES (:code, :libelle)
                RETURNING id
                """)
                .setParameter("code", code)
                .setParameter("libelle", libelle)
                .getSingleResult();
        long typeId = id.longValue();
        insertAudit(actorSubject, "CREATION", "TYPE_BIEN", typeId, code + " - " + libelle, actorIp);
        return typeId;
    }

    /** F-33 completion (0.74): agencies could be created and listed, never corrected. */
    public void updateAgency(String actorSubject, String actorRole, long agencyId, String nom,
                             String ville, String adresse, String telephone, String email,
                             String actorIp) {
        requireAdmin(actorSubject, actorRole);
        if (agencyId <= 0) {
            throw new IllegalArgumentException("Invalid agency ID");
        }
        requireText(nom, "nom", 150);
        requireText(ville, "ville", 100);
        requireText(adresse, "adresse", 255);
        optionalText(telephone, "telephone", 30);
        if (email != null && !email.isBlank()) {
            requireEmail(email, "email");
        }
        int updated = entityManager.createNativeQuery(
                "UPDATE agence SET nom = :nom, ville = :ville, adresse = :adresse,"
                        + " telephone = :tel, email = :email WHERE id = :id")
                .setParameter("nom", nom.trim())
                .setParameter("ville", ville.trim())
                .setParameter("adresse", adresse.trim())
                .setParameter("tel", telephone)
                .setParameter("email", email)
                .setParameter("id", agencyId)
                .executeUpdate();
        if (updated == 0) {
            throw new EntityNotFoundException("Agency not found");
        }
        insertAudit(actorSubject, "MODIFICATION", "AGENCE", agencyId,
                nom.trim() + " (" + ville.trim() + ")", actorIp);
    }

    /** F-33 completion (0.74): property types could be created and listed, never corrected.
     *  The code is the stable key referenced by biens, so only the label changes. */
    public void updatePropertyTypeLabel(String actorSubject, String actorRole, long typeId,
                                        String libelle, String actorIp) {
        requireAdmin(actorSubject, actorRole);
        if (typeId <= 0) {
            throw new IllegalArgumentException("Invalid property type ID");
        }
        requireText(libelle, "libelle", 100);
        int updated = entityManager.createNativeQuery(
                "UPDATE type_bien SET libelle = :libelle WHERE id = :id")
                .setParameter("libelle", libelle.trim())
                .setParameter("id", typeId)
                .executeUpdate();
        if (updated == 0) {
            throw new EntityNotFoundException("Property type not found");
        }
        insertAudit(actorSubject, "MODIFICATION", "TYPE_BIEN", typeId, libelle.trim(), actorIp);
    }

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private static void requireText(String value, String field, int maxLen) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " is required");
        }
        if (value.trim().length() > maxLen) {
            throw new IllegalArgumentException(field + " exceeds " + maxLen + " characters");
        }
    }

    private static void optionalText(String value, String field, int maxLen) {
        if (value != null && value.trim().length() > maxLen) {
            throw new IllegalArgumentException(field + " exceeds " + maxLen + " characters");
        }
    }

    private static void requireEmail(String value, String field) {
        requireText(value, field, 254);
        if (!EMAIL_PATTERN.matcher(value.trim()).matches()) {
            throw new IllegalArgumentException(field + " is not a valid email");
        }
    }

    private boolean agencyExists(long agenceId) {
        Number count = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM agence WHERE id = :id")
                .setParameter("id", agenceId)
                .getSingleResult();
        return count != null && count.longValue() > 0;
    }

    private Object[] findUserTarget(long userId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(
                "SELECT clerk_id, role FROM utilisateur WHERE id = :id")
                .setParameter("id", userId)
                .setMaxResults(1)
                .getResultList();
        if (rows.isEmpty()) {
            throw new EntityNotFoundException("User not found");
        }
        return rows.get(0);
    }

    /**
     * RM-08: insert-only audit entry on journal_audit (never update or delete).
     * Delegates to the core AuditTrailService (0.75), whose REQUIRES_NEW
     * transaction keeps the trace durable; the native insert remains only as
     * a fallback when no container injected the bean (unit tests).
     */
    private void insertAudit(String actorSubject, String action, String entite, Long entiteId,
                             String details, String actorIp) {
        String safeIp = (actorIp == null || actorIp.isBlank()) ? "internal" : actorIp.trim(); // honest fallback, never 0.0.0.0
        if (auditTrail != null) {
            auditTrail.record(actorSubject, action, entite, entiteId, details, safeIp);
            return;
        } 
        if (safeIp.length() > 64) {
            safeIp = safeIp.substring(0, 64);
        }
        String safeActor = actorSubject.length() > 100 ? actorSubject.substring(0, 100) : actorSubject;
        entityManager.createNativeQuery("""
                INSERT INTO journal_audit (utilisateur_login, action, entite, entite_id, details, adresse_ip)
                VALUES (:login, :action, :entite, :entiteId, :details, :ip)
                """)
                .setParameter("login", safeActor)
                .setParameter("action", action)
                .setParameter("entite", entite)
                .setParameter("entiteId", entiteId)
                .setParameter("details", details)
                .setParameter("ip", safeIp)
                .executeUpdate();
    }

    private static void requireAdmin(String subject, String role) {
        if (subject == null || subject.isBlank() || !Role.ADMIN.equals(role)) {
            throw new SecurityException("ADMIN role required");
        }
    }

    private static String normalizeRoleOrThrow(String role) {
        return Role.normalize(role)
                .filter(r -> role != null && !role.isBlank())
                .orElseThrow(() -> new IllegalArgumentException("Invalid role"));
    }

    static String csvCell(String raw) {
        String value = raw == null ? "" : raw;
        if (!value.isEmpty()) {
            char first = value.charAt(0);
            if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
                value = "'" + value;
            }
        }
        String escaped = value.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }

    private static String str(Object value) {
        return value == null ? null : value.toString();
    }

    private static LocalDateTime toDateTime(Object value) {
        if (value instanceof LocalDateTime dt) {
            return dt;
        }
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        return null;
    }
}
