package com.immogest.web.dashboard;

import com.immogest.web.security.Role;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * F-30 / F-31 role-scoped dashboard aggregation using parameterized SQL on immogest_core.
 * Never exposes JPA entities and never fabricates E3 metrics.
 */
@Stateless
@TransactionAttribute(TransactionAttributeType.SUPPORTS)
public class DashboardReportService {

    public record DashboardFilter(
            String ville,
            Long gestionnaireId,
            Long proprietaireId,
            LocalDate dateDebut,
            LocalDate dateFin
    ) {
    }

    public record CityDistributionDto(String ville, long total, long rented, long available) {
    }

    public record DashboardReportDto(
            long availableCount,
            long reservedCount,
            long rentedCount,
            long archivedCount,
            long activeLeasesCount,
            long pendingApplicationsCount,
            long upcomingVisitsCount,
            BigDecimal occupancyRatePercent,
            BigDecimal estimatedMonthlyFeesMad,
            List<CityDistributionDto> byCity,
            LocalDateTime generatedAt,
            String scopeLabel
    ) {
    }

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    public DashboardReportService() {
    }

    DashboardReportService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public DashboardReportDto buildReport(String subject, String role, DashboardFilter filter) {
        if (subject == null || subject.isBlank() || role == null) {
            throw new SecurityException("Authentication required");
        }
        if (!List.of(Role.ADMIN, Role.GESTIONNAIRE, Role.PROPRIETAIRE, Role.COMPTABLE).contains(role)) {
            throw new SecurityException("Role not authorized for dashboard");
        }

        Long scopedUserId = resolveUserId(subject);
        StringBuilder where = new StringBuilder(" WHERE 1=1 ");
        if (Role.GESTIONNAIRE.equals(role)) {
            where.append(" AND b.gestionnaire_id = :scopedUid ");
        } else if (Role.PROPRIETAIRE.equals(role)) {
            where.append(" AND p.utilisateur_id = :scopedUid ");
        }
        if (filter.ville() != null && !filter.ville().isBlank()) {
            where.append(" AND LOWER(b.ville) = LOWER(:ville) ");
        }
        if (filter.gestionnaireId() != null && (Role.ADMIN.equals(role) || Role.COMPTABLE.equals(role))) {
            where.append(" AND b.gestionnaire_id = :filterMgrId ");
        }
        if (filter.proprietaireId() != null && !Role.PROPRIETAIRE.equals(role)) {
            where.append(" AND b.proprietaire_id = :filterOwnerId ");
        }
        if (filter.dateDebut() != null) {
            where.append(" AND b.created_at >= :dateDebut ");
        }
        if (filter.dateFin() != null) {
            where.append(" AND b.created_at < :dateFinPlusOne ");
        }

        String baseFrom = " FROM bien b JOIN proprietaire p ON p.id = b.proprietaire_id " + where;

        Object[] counts = (Object[]) applyParams(entityManager.createNativeQuery("""
                SELECT
                    COUNT(*) FILTER (WHERE b.statut = 'DISPONIBLE'),
                    COUNT(*) FILTER (WHERE b.statut = 'RESERVE'),
                    COUNT(*) FILTER (WHERE b.statut = 'LOUE'),
                    COUNT(*) FILTER (WHERE b.statut = 'ARCHIVE')
                """ + baseFrom), role, scopedUserId, filter).getSingleResult();

        long available = toLong(counts[0]);
        long reserved = toLong(counts[1]);
        long rented = toLong(counts[2]);
        long archived = toLong(counts[3]);

        long activeBase = available + reserved + rented;
        BigDecimal occupancyRate = activeBase == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(rented * 100.0 / activeBase).setScale(1, RoundingMode.HALF_UP);

        Number activeLeases = (Number) applyParams(entityManager.createNativeQuery("""
                SELECT COUNT(DISTINCT bl.id)
                FROM bail bl
                JOIN bien b ON b.id = bl.bien_id
                JOIN proprietaire p ON p.id = b.proprietaire_id
                """ + where + " AND bl.statut = 'ACTIF' "), role, scopedUserId, filter).getSingleResult();

        Number pendingApps = (Number) applyParams(entityManager.createNativeQuery("""
                SELECT COUNT(DISTINCT c.id)
                FROM candidature c
                JOIN bien b ON b.id = c.bien_id
                JOIN proprietaire p ON p.id = b.proprietaire_id
                """ + where + " AND c.statut IN ('SOUMISE', 'FORCEE') "), role, scopedUserId, filter).getSingleResult();

        Number upcomingVisits = (Number) applyParams(entityManager.createNativeQuery("""
                SELECT COUNT(DISTINCT v.id)
                FROM visite v
                JOIN bien b ON b.id = v.bien_id
                JOIN proprietaire p ON p.id = b.proprietaire_id
                """ + where + " AND v.statut IN ('PLANIFIEE', 'CONFIRMEE') "), role, scopedUserId, filter).getSingleResult();

        Object feesObj = applyParams(entityManager.createNativeQuery("""
                SELECT COALESCE(SUM(bl.loyer_mensuel * COALESCE(m.taux_honoraires, 0) / 100.0), 0)
                FROM bail bl
                JOIN bien b ON b.id = bl.bien_id
                JOIN proprietaire p ON p.id = b.proprietaire_id
                LEFT JOIN mandat_gestion m ON m.id = b.mandat_id
                """ + where + " AND bl.statut = 'ACTIF' "), role, scopedUserId, filter).getSingleResult();

        BigDecimal fees = feesObj == null
                ? BigDecimal.ZERO
                : new BigDecimal(feesObj.toString()).setScale(2, RoundingMode.HALF_UP);

        @SuppressWarnings("unchecked")
        List<Object[]> cityRows = applyParams(entityManager.createNativeQuery("""
                SELECT b.ville,
                       COUNT(*),
                       COUNT(*) FILTER (WHERE b.statut = 'LOUE'),
                       COUNT(*) FILTER (WHERE b.statut = 'DISPONIBLE')
                """ + baseFrom + " GROUP BY b.ville ORDER BY COUNT(*) DESC, b.ville ASC "), role, scopedUserId, filter)
                .setMaxResults(15)
                .getResultList();

        List<CityDistributionDto> byCity = new ArrayList<>();
        for (Object[] row : cityRows) {
            byCity.add(new CityDistributionDto(
                    String.valueOf(row[0]),
                    toLong(row[1]),
                    toLong(row[2]),
                    toLong(row[3])
            ));
        }

        return new DashboardReportDto(
                available,
                reserved,
                rented,
                archived,
                activeLeases.longValue(),
                pendingApps.longValue(),
                upcomingVisits.longValue(),
                occupancyRate,
                fees,
                List.copyOf(byCity),
                LocalDateTime.now(),
                role
        );
    }

    private Query applyParams(Query query, String role, Long scopedUid, DashboardFilter filter) {
        if (Role.GESTIONNAIRE.equals(role) || Role.PROPRIETAIRE.equals(role)) {
            query.setParameter("scopedUid", scopedUid);
        }
        if (filter.ville() != null && !filter.ville().isBlank()) {
            query.setParameter("ville", filter.ville().trim());
        }
        if (filter.gestionnaireId() != null && (Role.ADMIN.equals(role) || Role.COMPTABLE.equals(role))) {
            query.setParameter("filterMgrId", filter.gestionnaireId());
        }
        if (filter.proprietaireId() != null && !Role.PROPRIETAIRE.equals(role)) {
            query.setParameter("filterOwnerId", filter.proprietaireId());
        }
        if (filter.dateDebut() != null) {
            query.setParameter("dateDebut", Date.valueOf(filter.dateDebut()));
        }
        if (filter.dateFin() != null) {
            query.setParameter("dateFinPlusOne", Date.valueOf(filter.dateFin().plusDays(1)));
        }
        return query;
    }

    private Long resolveUserId(String subject) {
        @SuppressWarnings("unchecked")
        List<Number> ids = entityManager.createNativeQuery("""
                SELECT id FROM utilisateur
                WHERE (keycloak_id = :sub OR login = :sub) AND actif = true
                """)
                .setParameter("sub", subject)
                .setMaxResults(1)
                .getResultList();
        if (ids.isEmpty()) {
            throw new SecurityException("No active user profile for dashboard");
        }
        return ids.get(0).longValue();
    }

    private static long toLong(Object val) {
        return val instanceof Number num ? num.longValue() : 0L;
    }
}
