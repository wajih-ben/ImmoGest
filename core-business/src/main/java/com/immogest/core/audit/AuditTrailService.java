package com.immogest.core.audit;

import com.immogest.core.entity.JournalAudit;
import jakarta.annotation.security.PermitAll;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

/**
 * Ecriture durable dans journal_audit (RM-08 / S-07).
 *
 * <p>Chaque appel s'execute dans sa propre transaction (REQUIRES_NEW) : la
 * trace d'un acces refuse survit donc au rollback de l'operation refusee,
 * contrairement a un persist dans la transaction courante. Bean interne,
 * sans interface distante ni exposition REST ; il n'est injecte que par le
 * code de securite/audit du coeur.</p>
 */
@Stateless
@PermitAll
public class AuditTrailService {

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    public AuditTrailService() {
    }

    AuditTrailService(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void record(String login, String action, String entite, Long entiteId, String details) {
        // IP reelle non disponible proprement cote EJB (phase 4) : ne pas inventer.
        record(login, action, entite, entiteId, details, "internal");
    }

    /**
     * Variante avec IP reelle quand l'appelant la connait (console admin F-33,
     * 0.75) : F-34 exige qui, quoi, quand et depuis quelle adresse.
     */
    @TransactionAttribute(TransactionAttributeType.REQUIRES_NEW)
    public void record(String login, String action, String entite, Long entiteId, String details,
                       String adresseIp) {
        if (entityManager == null) {
            return;
        }
        JournalAudit entry = new JournalAudit();
        entry.setUtilisateurLogin(truncate(login, 100));
        entry.setAction(truncate(action, 50));
        entry.setEntite(truncate(entite, 100));
        entry.setEntiteId(entiteId);
        entry.setDetails(details);
        entry.setAdresseIp(truncate(adresseIp, 64));
        entityManager.persist(entry);
        entityManager.flush();
    }

    private static String truncate(String value, int maxLen) {
        if (value == null || value.isBlank()) {
            return "system";
        }
        String trimmed = value.trim();
        return trimmed.length() > maxLen ? trimmed.substring(0, maxLen) : trimmed;
    }
}
