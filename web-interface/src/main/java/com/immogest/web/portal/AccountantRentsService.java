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
 * Queries immogest_core for the COMPTABLE rent schedule baseline (/comptable/loyers).
 */
@Stateless
@TransactionAttribute(TransactionAttributeType.SUPPORTS)
public class AccountantRentsService {

    public record LeaseRentSummaryDto(
            long bailId,
            String bailReference,
            String bienReference,
            String ville,
            String proprietaireNom,
            BigDecimal loyerMensuel,
            BigDecimal chargesMensuelles,
            LocalDate dateDebut,
            LocalDate dateFin,
            String statut
    ) {}

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager em;

    public AccountantRentsService() {
    }

    AccountantRentsService(EntityManager em) {
        this.em = em;
    }

    public List<LeaseRentSummaryDto> listActiveAndRecentLeases() {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery("""
                SELECT bl.id, bl.reference, b.reference, b.ville,
                       CONCAT(p.prenom, ' ', p.nom),
                       bl.loyer_mensuel, bl.charges_mensuelles,
                       bl.date_debut, bl.date_fin, bl.statut
                FROM bail bl
                JOIN bien b ON b.id = bl.bien_id
                JOIN proprietaire p ON p.id = b.proprietaire_id
                ORDER BY CASE WHEN bl.statut = 'ACTIF' THEN 0 ELSE 1 END, bl.id DESC
                """)
                .setMaxResults(50)
                .getResultList();

        return rows.stream().map(r -> new LeaseRentSummaryDto(
                r[0] instanceof Number n ? n.longValue() : 0L,
                str(r[1]),
                str(r[2]),
                str(r[3]),
                str(r[4]).trim(),
                toDecimal(r[5]),
                toDecimal(r[6]),
                toLocalDate(r[7]),
                toLocalDate(r[8]),
                str(r[9])
        )).toList();
    }

    private static String str(Object v) {
        return v == null ? "" : v.toString();
    }

    private static BigDecimal toDecimal(Object v) {
        return v instanceof BigDecimal bd ? bd : (v instanceof Number n ? BigDecimal.valueOf(n.doubleValue()) : BigDecimal.ZERO);
    }

    private static LocalDate toLocalDate(Object v) {
        if (v instanceof LocalDate ld) return ld;
        if (v instanceof Date d) return d.toLocalDate();
        return null;
    }
}
