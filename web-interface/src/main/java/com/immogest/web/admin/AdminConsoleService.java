package com.immogest.web.admin;

import com.immogest.web.security.Role;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * F-33 (users, roles, agencies, property types + Clerk sync) and F-34 / RM-08 read-only
 * audit inspection & export, backed by immogest_core parameterized SQL.
 */
@Stateless
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class AdminConsoleService {

    public record AdminUserDto(
            long id,
            String keycloakId,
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

    public record UserCreateRequest(
            String keycloakId,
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

    public AdminConsoleService() {
        this(new ClerkAdminClient());
    }

    AdminConsoleService(EntityManager entityManager, ClerkAdminClient clerkClient) {
        this.entityManager = entityManager;
        this.clerkClient = clerkClient;
    }

    private AdminConsoleService(ClerkAdminClient clerkClient) {
        this.clerkClient = clerkClient;
    }

    public List<AdminUserDto> listUsers(String actorSubject, String actorRole) {
        requireAdmin(actorSubject, actorRole);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT u.id, u.keycloak_id, u.login, u.email, u.nom, u.prenom,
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
        requireAdmin(actorSubject, actorRole);
        int capped = Math.max(1, Math.min(limit, 200));
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT id, utilisateur_login, action, entite, entite_id, details, adresse_ip, date_action
                FROM journal_audit
                ORDER BY date_action DESC, id DESC
                """).setMaxResults(capped).getResultList();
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

    public byte[] exportAuditCsv(String actorSubject, String actorRole, int limit, String actorIp) {
        List<AuditEntryDto> entries = listAuditLogs(actorSubject, actorRole, limit);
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
        if (req.agenceId() != null && !agencyExists(req.agenceId())) {
            throw new EntityNotFoundException("Agency not found");
        }

        Number duplicateCount = (Number) entityManager.createNativeQuery("""
                SELECT COUNT(*) FROM utilisateur
                WHERE LOWER(login) = LOWER(:login)
                   OR LOWER(email) = LOWER(:email)
                   OR (:kid IS NOT NULL AND keycloak_id = :kid)
                """)
                .setParameter("login", req.login())
                .setParameter("email", req.email())
                .setParameter("kid", req.keycloakId())
                .getSingleResult();
        if (duplicateCount != null && duplicateCount.longValue() > 0) {
            throw new IllegalStateException("A user with this login, email or Clerk ID already exists");
        }

        Number id = (Number) entityManager.createNativeQuery("""
                INSERT INTO utilisateur (keycloak_id, login, email, nom, prenom, telephone, role, actif, agence_id)
                VALUES (:kid, :login, :email, :nom, :prenom, :tel, :role, TRUE, :agenceId)
                RETURNING id
                """)
                .setParameter("kid", req.keycloakId())
                .setParameter("login", req.login())
                .setParameter("email", req.email())
                .setParameter("nom", req.nom())
                .setParameter("prenom", req.prenom())
                .setParameter("tel", req.telephone())
                .setParameter("role", normalizedRole)
                .setParameter("agenceId", req.agenceId())
                .getSingleResult();
        long userId = id.longValue();

        ClerkAdminClient.SyncResult sync = clerkClient.syncUserRole(req.keycloakId(), normalizedRole);
        insertAudit(actorSubject, "CREATION", "UTILISATEUR", userId,
                "role=" + normalizedRole + ", clerkSync=" + sync.statusCode(), actorIp);
        return new AdminActionOutcome(userId, sync.synced(), sync.statusCode());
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
        String targetKeycloakId = str(existing[0]);
        if (Objects.equals(actorSubject, targetKeycloakId) && !Role.ADMIN.equals(newRole)) {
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

        ClerkAdminClient.SyncResult sync = clerkClient.syncUserRole(targetKeycloakId, newRole);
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
        String targetKeycloakId = str(existing[0]);
        if (Objects.equals(actorSubject, targetKeycloakId) && !actif) {
            throw new IllegalStateException("An administrator cannot deactivate their own account");
        }

        entityManager.createNativeQuery("UPDATE utilisateur SET actif = :actif WHERE id = :id")
                .setParameter("actif", actif)
                .setParameter("id", userId)
                .executeUpdate();

        insertAudit(actorSubject, "MODIFICATION", "UTILISATEUR", userId, "actif=" + actif, actorIp);
    }

    public long createAgency(String actorSubject, String actorRole, String nom, String ville,
                             String adresse, String telephone, String email, String actorIp) {
        requireAdmin(actorSubject, actorRole);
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
        String code = codeRaw == null ? "" : codeRaw.trim().toUpperCase();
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
                "SELECT keycloak_id, role FROM utilisateur WHERE id = :id")
                .setParameter("id", userId)
                .setMaxResults(1)
                .getResultList();
        if (rows.isEmpty()) {
            throw new EntityNotFoundException("User not found");
        }
        return rows.getFirst();
    }

    /** RM-08: insert-only audit entry on journal_audit (never update or delete). */
    private void insertAudit(String actorSubject, String action, String entite, Long entiteId,
                             String details, String actorIp) {
        String safeIp = (actorIp == null || actorIp.isBlank()) ? "0.0.0.0" : actorIp.trim();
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
