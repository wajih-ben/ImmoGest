package com.immogest.web.portal;

import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Read model for the authenticated LOCATAIRE home: reserved offer or signed lease.
 */
@Stateless
@TransactionAttribute(TransactionAttributeType.SUPPORTS)
public class TenantHomeService {

    public record TenantHomeDto(
            long bienId,
            String reference,
            String typeDiscriminant,
            String rue,
            String ville,
            String quartier,
            String codePostal,
            BigDecimal surface,
            int nbPieces,
            BigDecimal loyerBase,
            BigDecimal charges,
            String statutBien,
            Long candidatureId,
            String statutCandidature,
            LocalDateTime dateLimiteSignature,
            Long bailId,
            String bailReference,
            LocalDate dateDebut,
            LocalDate dateFin,
            BigDecimal loyerMensuel,
            BigDecimal chargesMensuelles,
            BigDecimal depotGarantie,
            String statutBail
    ) {
        public boolean reserved() {
            return "RESERVE".equals(statutBien) || "RETENUE".equals(statutCandidature);
        }

        public boolean rented() {
            return "LOUE".equals(statutBien) || "ACTIF".equals(statutBail);
        }

        public boolean hasLease() {
            return bailId != null;
        }

        public String dateLimiteSignatureLabel() {
            if (dateLimiteSignature == null) {
                return "";
            }
            return dateLimiteSignature.format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"));
        }
    }

    public record TenantHomeView(TenantHomeDto home) {
        public boolean hasHome() {
            return home != null;
        }
    }

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager em;

    public TenantHomeService() {
    }

    public TenantHomeService(EntityManager em) {
        this.em = em;
    }

    public TenantHomeView loadForSubject(String subject) {
        if (subject == null || subject.isBlank()) {
            throw new SecurityException("Authenticated subject required");
        }
        TenantHomeDto leased = firstHome(leaseQuery(), subject);
        if (leased != null) {
            return new TenantHomeView(leased);
        }
        return new TenantHomeView(firstHome(reservedQuery(), subject));
    }

    private TenantHomeDto firstHome(String sql, String subject) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = em.createNativeQuery(sql)
                .setParameter("sub", subject)
                .setMaxResults(1)
                .getResultList();
        if (rows.isEmpty()) {
            return null;
        }
        return map(rows.get(0));
    }

    private static String leaseQuery() {
        return """
                SELECT b.id, b.reference, b.type_discriminant, b.rue, b.ville, b.quartier, b.code_postal,
                       b.surface, b.nb_pieces, b.loyer_base, b.charges, b.statut,
                       c.id, c.statut, c.date_limite_signature,
                       bl.id, bl.reference, bl.date_debut, bl.date_fin,
                       bl.loyer_mensuel, bl.charges_mensuelles, bl.depot_garantie, bl.statut
                FROM bail bl
                JOIN candidat ca ON ca.id = bl.locataire_id
                JOIN utilisateur u ON u.id = ca.utilisateur_id
                JOIN bien b ON b.id = bl.bien_id
                LEFT JOIN candidature c ON c.id = bl.candidature_id
                WHERE (u.clerk_id = :sub OR u.login = :sub)
                  AND u.actif = true AND u.role = 'LOCATAIRE'
                  AND bl.statut IN ('EN_ATTENTE_SIGNATURE', 'ACTIF')
                ORDER BY CASE WHEN bl.statut = 'ACTIF' THEN 0 ELSE 1 END, bl.id DESC
                """;
    }

    private static String reservedQuery() {
        return """
                SELECT b.id, b.reference, b.type_discriminant, b.rue, b.ville, b.quartier, b.code_postal,
                       b.surface, b.nb_pieces, b.loyer_base, b.charges, b.statut,
                       c.id, c.statut, c.date_limite_signature,
                       bl.id, bl.reference, bl.date_debut, bl.date_fin,
                       bl.loyer_mensuel, bl.charges_mensuelles, bl.depot_garantie, bl.statut
                FROM candidature c
                JOIN candidat ca ON ca.id = c.candidat_id
                JOIN utilisateur u ON u.id = ca.utilisateur_id
                JOIN bien b ON b.id = c.bien_id
                LEFT JOIN bail bl ON bl.candidature_id = c.id
                WHERE (u.clerk_id = :sub OR u.login = :sub)
                  AND u.actif = true AND u.role = 'LOCATAIRE'
                  AND c.statut = 'RETENUE'
                  AND b.statut = 'RESERVE'
                ORDER BY c.id DESC
                """;
    }

    private static TenantHomeDto map(Object[] r) {
        return new TenantHomeDto(
                toLong(r[0]),
                str(r[1]),
                str(r[2]),
                str(r[3]),
                str(r[4]),
                str(r[5]),
                str(r[6]),
                toDecimal(r[7]),
                toInt(r[8]),
                toDecimal(r[9]),
                toDecimal(r[10]),
                str(r[11]),
                toNullableLong(r[12]),
                str(r[13]),
                toLocalDateTime(r[14]),
                toNullableLong(r[15]),
                str(r[16]),
                toLocalDate(r[17]),
                toLocalDate(r[18]),
                toNullableDecimal(r[19]),
                toNullableDecimal(r[20]),
                toNullableDecimal(r[21]),
                str(r[22])
        );
    }

    private static long toLong(Object v) {
        return v instanceof Number n ? n.longValue() : 0L;
    }

    private static Long toNullableLong(Object v) {
        return v instanceof Number n ? n.longValue() : null;
    }

    private static int toInt(Object v) {
        return v instanceof Number n ? n.intValue() : 0;
    }

    private static BigDecimal toDecimal(Object v) {
        BigDecimal value = toNullableDecimal(v);
        return value == null ? BigDecimal.ZERO : value;
    }

    private static BigDecimal toNullableDecimal(Object v) {
        if (v instanceof BigDecimal bd) {
            return bd;
        }
        if (v instanceof Number n) {
            return BigDecimal.valueOf(n.doubleValue());
        }
        return null;
    }

    private static String str(Object v) {
        return v == null ? "" : v.toString();
    }

    private static LocalDate toLocalDate(Object v) {
        if (v instanceof LocalDate ld) {
            return ld;
        }
        if (v instanceof java.sql.Date d) {
            return d.toLocalDate();
        }
        if (v instanceof java.util.Date d) {
            return d.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDate();
        }
        return null;
    }

    private static LocalDateTime toLocalDateTime(Object v) {
        if (v instanceof LocalDateTime ldt) {
            return ldt;
        }
        if (v instanceof Timestamp ts) {
            return ts.toLocalDateTime();
        }
        if (v instanceof java.util.Date d) {
            return d.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
        }
        return null;
    }
}
