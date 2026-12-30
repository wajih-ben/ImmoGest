package com.immogest.web.support;

import com.immogest.core.ejb.ManagerAccess;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;

/** Human-readable choices for forms; IDs remain only as submitted option values. */
@Stateless
@TransactionAttribute(TransactionAttributeType.SUPPORTS)
public class UiReferenceService {
    public record Choice(long id, String label) {}

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager em;

    @EJB
    private ManagerAccess managerAccess;

    @RolesAllowed("AGENT_VISITE")
    public List<Choice> availableProperties() {
        return choices("""
                SELECT id, reference || ' — ' || ville || COALESCE(' (' || quartier || ')', '')
                FROM bien WHERE statut = 'DISPONIBLE' ORDER BY reference
                """);
    }

    @RolesAllowed("AGENT_VISITE")
    public List<Choice> properties() {
        return choices("""
                SELECT id, reference || ' — ' || ville || COALESCE(' (' || quartier || ')', '')
                FROM bien ORDER BY reference
                """);
    }

    @RolesAllowed("AGENT_VISITE")
    public List<Choice> candidates() {
        return choices("""
                SELECT id, prenom || ' ' || nom || ' — ' || email
                FROM candidat ORDER BY nom, prenom, id
                """);
    }

    @RolesAllowed("GESTIONNAIRE")
    public List<Choice> residences() {
        return choices("SELECT id, nom || ' — ' || ville FROM residence ORDER BY nom, id");
    }

    @RolesAllowed("GESTIONNAIRE")
    public List<Choice> mandates() {
        return choices("""
                SELECT m.id, m.reference || ' — ' || p.prenom || ' ' || p.nom
                FROM mandat_gestion m JOIN proprietaire p ON p.id = m.proprietaire_id
                ORDER BY p.nom, m.reference
                """);
    }

    @RolesAllowed("GESTIONNAIRE")
    public List<Choice> applicationsForProperty(long bienId, String statusFilter) {
        if (bienId <= 0) return List.of();
        var bien = em.find(com.immogest.core.entity.Bien.class, bienId);
        managerAccess.requireDirectPortfolio(bien);
        String statuses = "RETENUE".equals(statusFilter)
                ? "'RETENUE'" : "'SOUMISE', 'FORCEE', 'LISTE_ATTENTE'";
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery("""
                SELECT ca.id, c.prenom || ' ' || c.nom || ' — ' || ca.statut
                FROM candidature ca JOIN candidat c ON c.id = ca.candidat_id
                WHERE ca.bien_id = :bienId AND ca.statut IN (""" + statuses + ") " +
                "ORDER BY ca.created_at DESC, ca.id DESC")
                .setParameter("bienId", bienId)
                .setMaxResults(500).getResultList();
        return rows.stream().map(row -> new Choice(((Number) row[0]).longValue(), String.valueOf(row[1]))).toList();
    }

    @RolesAllowed("GESTIONNAIRE")
    public List<Choice> blockedApplications() {
        List<Long> managerIds = managerAccess.accessibleManagerIds();
        if (managerIds.isEmpty()) return List.of();
        List<Object[]> rows = em.createQuery("""
                SELECT ca.id, c.prenom, c.nom, b.reference
                FROM Candidature ca JOIN ca.candidat c JOIN ca.bien b
                WHERE ca.statut = 'BLOQUEE_SOLVABILITE' AND b.gestionnaire.id IN :managerIds
                ORDER BY ca.createdAt DESC, ca.id DESC
                """, Object[].class)
                .setParameter("managerIds", managerIds).setMaxResults(500).getResultList();
        return rows.stream().map(row -> new Choice(((Number) row[0]).longValue(),
                row[1] + " " + row[2] + " — " + row[3])).toList();
    }

    @RolesAllowed({"ADMIN", "COMPTABLE"})
    public List<Choice> managers() {
        return choices("""
                SELECT id, prenom || ' ' || nom || ' — ' || email
                FROM utilisateur WHERE role = 'GESTIONNAIRE' AND actif = true ORDER BY nom, prenom
                """);
    }

    @RolesAllowed({"ADMIN", "COMPTABLE", "GESTIONNAIRE"})
    public List<Choice> owners() {
        return choices("""
                SELECT id, prenom || ' ' || nom || ' — ' || email
                FROM proprietaire ORDER BY nom, prenom
                """);
    }

    @RolesAllowed("GESTIONNAIRE")
    public List<Choice> unlinkedOwnerAccounts() {
        var manager = managerAccess.current();
        Long agencyId = manager.getAgence() == null ? null : manager.getAgence().getId();
        String agencyFilter = agencyId == null ? "u.agence_id IS NULL" : "u.agence_id = :agencyId";
        @SuppressWarnings("unchecked")
        var query = em.createNativeQuery("""
                SELECT u.id, u.prenom || ' ' || u.nom || ' — ' || u.email
                FROM utilisateur u
                WHERE u.role = 'PROPRIETAIRE' AND u.actif = TRUE
                  AND %s
                  AND NOT EXISTS (SELECT 1 FROM proprietaire p WHERE p.utilisateur_id = u.id)
                ORDER BY u.nom, u.prenom, u.id
                """.formatted(agencyFilter));
        if (agencyId != null) query.setParameter("agencyId", agencyId);
        List<Object[]> rows = query.setMaxResults(500).getResultList();
        return rows.stream().map(row -> new Choice(((Number) row[0]).longValue(), String.valueOf(row[1]))).toList();
    }

    @RolesAllowed("GESTIONNAIRE")
    public String propertyLabel(long id) {
        return findLabel("SELECT reference || ' — ' || ville FROM bien WHERE id = :id", id);
    }

    @RolesAllowed("GESTIONNAIRE")
    public String leaseLabel(long id) {
        return findLabel("SELECT reference FROM bail WHERE id = :id", id);
    }

    @RolesAllowed("TECHNICIEN")
    public Map<String, String> propertyLabels(List<String> ids) {
        Map<String, String> labels = new LinkedHashMap<>();
        List<Long> numericIds = numericIds(ids);
        if (numericIds.isEmpty()) return labels;
        List<Object[]> rows = em.createQuery("SELECT b.id, b.reference, b.adresse.ville FROM Bien b WHERE b.id IN :ids", Object[].class)
                .setParameter("ids", numericIds).getResultList();
        for (Object[] row : rows) labels.put(String.valueOf(row[0]), row[1] + " — " + row[2]);
        return labels;
    }

    @RolesAllowed("COMPTABLE")
    public Map<String, String> leaseLabels(List<String> ids) {
        Map<String, String> labels = new LinkedHashMap<>();
        List<Long> numericIds = numericIds(ids);
        if (numericIds.isEmpty()) return labels;
        List<Object[]> rows = em.createQuery("SELECT l.id, l.reference FROM Bail l WHERE l.id IN :ids", Object[].class)
                .setParameter("ids", numericIds).getResultList();
        for (Object[] row : rows) labels.put(String.valueOf(row[0]), String.valueOf(row[1]));
        return labels;
    }

    private static List<Long> numericIds(List<String> ids) {
        if (ids == null) return List.of();
        return ids.stream().filter(java.util.Objects::nonNull).distinct().limit(100).flatMap(value -> {
            try {
                long id = Long.parseLong(value);
                return id > 0 ? java.util.stream.Stream.of(id) : java.util.stream.Stream.empty();
            } catch (NumberFormatException ex) {
                return java.util.stream.Stream.empty();
            }
        }).toList();
    }

    private String findLabel(String sql, long id) {
        if (id <= 0) return null;
        List<?> rows = em.createNativeQuery(sql).setParameter("id", id).setMaxResults(1).getResultList();
        return rows.isEmpty() ? null : String.valueOf(rows.get(0));
    }

    private List<Choice> choices(String sql) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery(sql).setMaxResults(500).getResultList();
        return rows.stream().map(row -> new Choice(((Number) row[0]).longValue(), String.valueOf(row[1]))).toList();
    }
}
