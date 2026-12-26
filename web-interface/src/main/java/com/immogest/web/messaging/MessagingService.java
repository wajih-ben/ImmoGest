package com.immogest.web.messaging;

import com.immogest.web.messaging.MessagingDtos.ChatMessageDto;
import com.immogest.web.messaging.MessagingDtos.ChatPageDto;
import com.immogest.web.messaging.MessagingDtos.LeaseChatSummaryDto;
import com.immogest.web.messaging.MessagingDtos.ResidenceMessageDto;
import com.immogest.web.messaging.MessagingDtos.ResidenceSummaryDto;
import com.immogest.web.security.Role;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;

/**
 * F-28 (residence feed + read receipts) and F-29 (lease chat) backed by existing SQL tables
 * message_residence, accuse_lecture, and message_chat. All queries are parameterized (S-11).
 */
@Stateless
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class MessagingService {

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    public MessagingService() {
    }

    MessagingService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public List<ResidenceSummaryDto> listAccessibleResidences(String subject, String role) {
        UserIdentity user = requireActiveUser(subject);
        if (Role.ADMIN.equals(role)) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery(
                    "SELECT r.id, r.nom, r.ville, r.quartier FROM residence r ORDER BY r.nom, r.id"
            ).getResultList();
            return rows.stream().map(MessagingService::toResidence).toList();
        }

        if (Role.GESTIONNAIRE.equals(role)) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery("""
                    SELECT DISTINCT r.id, r.nom, r.ville, r.quartier
                    FROM residence r
                    JOIN bien b ON b.residence_id = r.id
                    WHERE b.gestionnaire_id = :uid
                    ORDER BY r.nom, r.id
                    """).setParameter("uid", user.id()).getResultList();
            return rows.stream().map(MessagingService::toResidence).toList();
        }

        if (Role.PROPRIETAIRE.equals(role)) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery("""
                    SELECT DISTINCT r.id, r.nom, r.ville, r.quartier
                    FROM residence r
                    JOIN bien b ON b.residence_id = r.id
                    JOIN proprietaire p ON p.id = b.proprietaire_id
                    WHERE p.utilisateur_id = :uid
                    ORDER BY r.nom, r.id
                    """).setParameter("uid", user.id()).getResultList();
            return rows.stream().map(MessagingService::toResidence).toList();
        }

        if (Role.LOCATAIRE.equals(role)) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery("""
                    SELECT DISTINCT r.id, r.nom, r.ville, r.quartier
                    FROM residence r
                    JOIN bien b ON b.residence_id = r.id
                    JOIN bail bl ON bl.bien_id = b.id
                    JOIN candidat c ON c.id = bl.locataire_id
                    WHERE c.utilisateur_id = :uid
                      AND bl.statut IN ('ACTIF', 'EN_ATTENTE_SIGNATURE')
                    ORDER BY r.nom, r.id
                    """).setParameter("uid", user.id()).getResultList();
            return rows.stream().map(MessagingService::toResidence).toList();
        }

        return List.of();
    }

    public boolean hasResidenceAccess(String subject, String role, long residenceId) {
        if (residenceId <= 0 || subject == null || subject.isBlank() || role == null) {
            return false;
        }
        return listAccessibleResidences(subject, role).stream().anyMatch(r -> r.id() == residenceId);
    }

    public boolean canPostResidence(String role) {
        return Role.ADMIN.equals(role) || Role.GESTIONNAIRE.equals(role);
    }

    public List<ResidenceMessageDto> listResidenceMessages(String subject, String role, long residenceId) {
        if (residenceId <= 0) {
            throw new IllegalArgumentException("Invalid residence ID");
        }
        UserIdentity user = requireActiveUser(subject);
        if (!hasResidenceAccess(subject, role, residenceId)) {
            throw new SecurityException("Access denied to residence feed");
        }

        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT m.id,
                       m.residence_id,
                       m.auteur_id,
                       (u.prenom || ' ' || u.nom) AS auteur_nom,
                       m.titre,
                       m.contenu,
                       m.date_envoi,
                       (SELECT COUNT(*) FROM accuse_lecture al WHERE al.message_residence_id = m.id) AS nb_accuses,
                       EXISTS (
                           SELECT 1 FROM accuse_lecture me
                           WHERE me.message_residence_id = m.id AND me.utilisateur_id = :uid
                       ) AS lu_par_moi
                FROM message_residence m
                JOIN utilisateur u ON u.id = m.auteur_id
                WHERE m.residence_id = :resId
                ORDER BY m.date_envoi DESC, m.id DESC
                """)
                .setParameter("uid", user.id())
                .setParameter("resId", residenceId)
                .getResultList();

        return rows.stream().map(r -> new ResidenceMessageDto(
                ((Number) r[0]).longValue(),
                ((Number) r[1]).longValue(),
                ((Number) r[2]).longValue(),
                String.valueOf(r[3]),
                String.valueOf(r[4]),
                String.valueOf(r[5]),
                toLocalDateTime(r[6]),
                ((Number) r[7]).longValue(),
                Boolean.TRUE.equals(r[8])
        )).toList();
    }

    public ResidenceMessageDto postResidenceMessage(String subject, String role, long residenceId,
                                                    String titre, String contenu) {
        if (residenceId <= 0) {
            throw new IllegalArgumentException("Invalid residence ID");
        }
        if (!canPostResidence(role)) {
            throw new SecurityException("Only managers or admins can post residence announcements");
        }
        UserIdentity user = requireActiveUser(subject);
        if (!hasResidenceAccess(subject, role, residenceId)) {
            throw new SecurityException("Access denied to residence feed");
        }
        String cleanTitle = requireTrimmed(titre, 150, "Announcement title");
        String cleanBody = requireTrimmed(contenu, 4000, "Announcement content");

        Object[] inserted = (Object[]) entityManager.createNativeQuery("""
                INSERT INTO message_residence (residence_id, auteur_id, titre, contenu)
                VALUES (:resId, :uid, :titre, :contenu)
                RETURNING id, date_envoi
                """)
                .setParameter("resId", residenceId)
                .setParameter("uid", user.id())
                .setParameter("titre", cleanTitle)
                .setParameter("contenu", cleanBody)
                .getSingleResult();

        return new ResidenceMessageDto(
                ((Number) inserted[0]).longValue(),
                residenceId,
                user.id(),
                user.fullName(),
                cleanTitle,
                cleanBody,
                toLocalDateTime(inserted[1]),
                0L,
                false
        );
    }

    public long acknowledgeResidenceMessage(String subject, String role, long messageId) {
        if (messageId <= 0) {
            throw new IllegalArgumentException("Invalid message ID");
        }
        UserIdentity user = requireActiveUser(subject);
        @SuppressWarnings("unchecked")
        List<Number> resIds = entityManager.createNativeQuery(
                "SELECT residence_id FROM message_residence WHERE id = :mid"
        ).setParameter("mid", messageId).getResultList();
        if (resIds.isEmpty()) {
            throw new EntityNotFoundException("Residence message not found");
        }
        long residenceId = resIds.get(0).longValue();
        if (!hasResidenceAccess(subject, role, residenceId)) {
            throw new SecurityException("Access denied to residence message");
        }

        entityManager.createNativeQuery("""
                INSERT INTO accuse_lecture (message_residence_id, utilisateur_id)
                VALUES (:mid, :uid)
                ON CONFLICT (message_residence_id, utilisateur_id) DO NOTHING
                """)
                .setParameter("mid", messageId)
                .setParameter("uid", user.id())
                .executeUpdate();

        Number count = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM accuse_lecture WHERE message_residence_id = :mid"
        ).setParameter("mid", messageId).getSingleResult();
        return count.longValue();
    }

    public List<LeaseChatSummaryDto> listAccessibleLeases(String subject, String role) {
        UserIdentity user = requireActiveUser(subject);
        if (Role.ADMIN.equals(role)) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery("""
                    SELECT bl.id, bl.reference, b.reference, bl.statut
                    FROM bail bl
                    JOIN bien b ON b.id = bl.bien_id
                    ORDER BY bl.id DESC
                    """).getResultList();
            return rows.stream().map(MessagingService::toLeaseSummary).toList();
        }
        if (Role.GESTIONNAIRE.equals(role)) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery("""
                    SELECT bl.id, bl.reference, b.reference, bl.statut
                    FROM bail bl
                    JOIN bien b ON b.id = bl.bien_id
                    WHERE b.gestionnaire_id = :uid
                    ORDER BY bl.id DESC
                    """).setParameter("uid", user.id()).getResultList();
            return rows.stream().map(MessagingService::toLeaseSummary).toList();
        }
        if (Role.LOCATAIRE.equals(role)) {
            @SuppressWarnings("unchecked")
            List<Object[]> rows = entityManager.createNativeQuery("""
                    SELECT bl.id, bl.reference, b.reference, bl.statut
                    FROM bail bl
                    JOIN bien b ON b.id = bl.bien_id
                    JOIN candidat c ON c.id = bl.locataire_id
                    WHERE c.utilisateur_id = :uid
                    ORDER BY bl.id DESC
                    """).setParameter("uid", user.id()).getResultList();
            return rows.stream().map(MessagingService::toLeaseSummary).toList();
        }
        return List.of();
    }

    public boolean hasLeaseChatAccess(String subject, String role, long bailId) {
        if (bailId <= 0 || subject == null || subject.isBlank() || role == null) {
            return false;
        }
        return listAccessibleLeases(subject, role).stream().anyMatch(l -> l.bailId() == bailId);
    }

    public ChatPageDto listChatMessages(String subject, String role, long bailId, int page, int pageSize) {
        if (bailId <= 0 || page < 0 || pageSize < 1 || pageSize > 100) {
            throw new IllegalArgumentException("Invalid lease chat pagination");
        }
        requireActiveUser(subject);
        if (!hasLeaseChatAccess(subject, role, bailId)) {
            throw new SecurityException("Access denied to lease chat");
        }

        Number totalNum = (Number) entityManager.createNativeQuery(
                "SELECT COUNT(*) FROM message_chat WHERE bail_id = :bailId"
        ).setParameter("bailId", bailId).getSingleResult();
        long total = totalNum.longValue();

        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT mc.id,
                       mc.bail_id,
                       mc.expediteur_id,
                       (u.prenom || ' ' || u.nom) AS expediteur_nom,
                       mc.contenu,
                       mc.lu,
                       mc.date_envoi
                FROM message_chat mc
                JOIN utilisateur u ON u.id = mc.expediteur_id
                WHERE mc.bail_id = :bailId
                ORDER BY mc.date_envoi DESC, mc.id DESC
                """)
                .setParameter("bailId", bailId)
                .setFirstResult(page * pageSize)
                .setMaxResults(pageSize)
                .getResultList();

        List<ChatMessageDto> items = rows.stream().map(r -> new ChatMessageDto(
                ((Number) r[0]).longValue(),
                ((Number) r[1]).longValue(),
                ((Number) r[2]).longValue(),
                String.valueOf(r[3]),
                String.valueOf(r[4]),
                Boolean.TRUE.equals(r[5]),
                toLocalDateTime(r[6])
        )).toList();

        return new ChatPageDto(items, total, page, pageSize);
    }

    public ChatMessageDto sendChatMessage(String subject, String role, long bailId, String contenu) {
        if (bailId <= 0) {
            throw new IllegalArgumentException("Invalid lease ID");
        }
        UserIdentity user = requireActiveUser(subject);
        if (!hasLeaseChatAccess(subject, role, bailId)) {
            throw new SecurityException("Access denied to lease chat");
        }
        String cleanBody = requireTrimmed(contenu, 4000, "Chat message");

        Object[] inserted = (Object[]) entityManager.createNativeQuery("""
                INSERT INTO message_chat (bail_id, expediteur_id, contenu, lu)
                VALUES (:bailId, :uid, :contenu, false)
                RETURNING id, date_envoi
                """)
                .setParameter("bailId", bailId)
                .setParameter("uid", user.id())
                .setParameter("contenu", cleanBody)
                .getSingleResult();

        return new ChatMessageDto(
                ((Number) inserted[0]).longValue(),
                bailId,
                user.id(),
                user.fullName(),
                cleanBody,
                false,
                toLocalDateTime(inserted[1])
        );
    }

    private UserIdentity requireActiveUser(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new SecurityException("Authenticated user required");
        }
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT id, prenom, nom FROM utilisateur
                WHERE (keycloak_id = :sub OR login = :sub) AND actif = true
                """)
                .setParameter("sub", subject)
                .setMaxResults(1)
                .getResultList();
        if (rows.isEmpty()) {
            throw new SecurityException("No active user profile for caller");
        }
        Object[] row = rows.get(0);
        return new UserIdentity(((Number) row[0]).longValue(), row[1] + " " + row[2]);
    }

    private record UserIdentity(long id, String fullName) {
    }

    private static ResidenceSummaryDto toResidence(Object[] row) {
        return new ResidenceSummaryDto(
                ((Number) row[0]).longValue(),
                String.valueOf(row[1]),
                String.valueOf(row[2]),
                row[3] == null ? null : String.valueOf(row[3])
        );
    }

    private static LeaseChatSummaryDto toLeaseSummary(Object[] row) {
        return new LeaseChatSummaryDto(
                ((Number) row[0]).longValue(),
                String.valueOf(row[1]),
                String.valueOf(row[2]),
                String.valueOf(row[3])
        );
    }

    private static LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (value instanceof LocalDateTime ldt) {
            return ldt;
        }
        return LocalDateTime.now();
    }

    private static String requireTrimmed(String raw, int maxLen, String label) {
        if (raw == null || raw.isBlank() || raw.trim().length() > maxLen) {
            throw new IllegalArgumentException(label + " must be 1 to " + maxLen + " characters");
        }
        return raw.trim();
    }
}
