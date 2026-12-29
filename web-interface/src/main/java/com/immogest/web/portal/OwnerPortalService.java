package com.immogest.web.portal;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

/**
 * Queries immogest_core for the authenticated PROPRIETAIRE portal (/proprietaire/biens).
 */
@Stateless
@TransactionAttribute(TransactionAttributeType.SUPPORTS)
public class OwnerPortalService {

    public record OwnerPropertyDto(
            long id,
            String reference,
            String typeDiscriminant,
            String ville,
            String quartier,
            BigDecimal surface,
            int nbPieces,
            BigDecimal loyerBase,
            BigDecimal charges,
            String statut
    ) {}

    public record OwnerMandateDto(
            long id,
            String reference,
            BigDecimal tauxHonoraires,
            LocalDate dateDebut,
            LocalDate dateFin,
            String statut
    ) {}

    public record OwnerLeaseDto(
            long id,
            String reference,
            String bienReference,
            LocalDate dateDebut,
            LocalDate dateFin,
            BigDecimal loyerMensuel,
            String statut
    ) {}

    public record OwnerPortfolioView(
            List<OwnerPropertyDto> properties,
            List<OwnerMandateDto> mandates,
            List<OwnerLeaseDto> leases,
            long rentedCount,
            long availableCount
    ) {}

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager em;

    public OwnerPortalService() {
    }

    OwnerPortalService(EntityManager em) {
        this.em = em;
    }

    public OwnerPortfolioView loadForSubject(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new SecurityException("Authenticated subject required");
        }

        @SuppressWarnings("unchecked")
        List<Object[]> propRows = em.createNativeQuery("""
                SELECT b.id, b.reference, b.type_discriminant, b.ville, b.quartier,
                       b.surface, b.nb_pieces, b.loyer_base, b.charges, b.statut
                FROM bien b
                JOIN proprietaire p ON p.id = b.proprietaire_id
                JOIN utilisateur u ON u.id = p.utilisateur_id
                WHERE u.clerk_id = :sub OR u.login = :sub
                ORDER BY b.id DESC
                """)
                .setParameter("sub", subject)
                .setMaxResults(100)
                .getResultList();

        List<OwnerPropertyDto> properties = propRows.stream().map(r -> new OwnerPropertyDto(
                toLong(r[0]),
                str(r[1]),
                str(r[2]),
                str(r[3]),
                str(r[4]),
                toDecimal(r[5]),
                toInt(r[6]),
                toDecimal(r[7]),
                toDecimal(r[8]),
                str(r[9])
        )).toList();

        @SuppressWarnings("unchecked")
        List<Object[]> mandateRows = em.createNativeQuery("""
                SELECT m.id, m.reference, m.taux_honoraires, m.date_debut, m.date_fin, m.statut
                FROM mandat_gestion m
                JOIN proprietaire p ON p.id = m.proprietaire_id
                JOIN utilisateur u ON u.id = p.utilisateur_id
                WHERE u.clerk_id = :sub OR u.login = :sub
                ORDER BY m.date_debut DESC, m.id DESC
                """)
                .setParameter("sub", subject)
                .setMaxResults(50)
                .getResultList();

        List<OwnerMandateDto> mandates = mandateRows.stream().map(r -> new OwnerMandateDto(
                toLong(r[0]),
                str(r[1]),
                toDecimal(r[2]),
                toLocalDate(r[3]),
                toLocalDate(r[4]),
                str(r[5])
        )).toList();

        @SuppressWarnings("unchecked")
        List<Object[]> leaseRows = em.createNativeQuery("""
                SELECT bl.id, bl.reference, b.reference, bl.date_debut, bl.date_fin,
                       bl.loyer_mensuel, bl.statut
                FROM bail bl
                JOIN bien b ON b.id = bl.bien_id
                JOIN proprietaire p ON p.id = b.proprietaire_id
                JOIN utilisateur u ON u.id = p.utilisateur_id
                WHERE u.clerk_id = :sub OR u.login = :sub
                ORDER BY bl.id DESC
                """)
                .setParameter("sub", subject)
                .setMaxResults(50)
                .getResultList();

        List<OwnerLeaseDto> leases = leaseRows.stream().map(r -> new OwnerLeaseDto(
                toLong(r[0]),
                str(r[1]),
                str(r[2]),
                toLocalDate(r[3]),
                toLocalDate(r[4]),
                toDecimal(r[5]),
                str(r[6])
        )).toList();

        long rented = properties.stream().filter(p -> "LOUE".equals(p.statut())).count();
        long available = properties.stream().filter(p -> "DISPONIBLE".equals(p.statut())).count();
        return new OwnerPortfolioView(properties, mandates, leases, rented, available);
    }

    private static long toLong(Object v) {
        return v instanceof Number n ? n.longValue() : 0L;
    }

    private static int toInt(Object v) {
        return v instanceof Number n ? n.intValue() : 0;
    }

    private static BigDecimal toDecimal(Object v) {
        return v instanceof BigDecimal bd ? bd : (v instanceof Number n ? BigDecimal.valueOf(n.doubleValue()) : BigDecimal.ZERO);
    }

    private static String str(Object v) {
        return v == null ? "" : v.toString();
    }

    private static LocalDate toLocalDate(Object v) {
        if (v instanceof LocalDate ld) return ld;
        if (v instanceof java.sql.Date d) return d.toLocalDate();
        if (v instanceof java.util.Date d) return d.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate();
        return null;
    }
}
