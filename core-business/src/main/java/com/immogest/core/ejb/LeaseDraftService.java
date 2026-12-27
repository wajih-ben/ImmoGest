package com.immogest.core.ejb;

import com.immogest.core.audit.AuditInterceptor;
import com.immogest.core.dto.LeaseDraftRequest;
import com.immogest.core.dto.LeaseDto;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidature;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.interceptor.Interceptors;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceContext;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

/** F-11 creates a lease awaiting signature from the retained candidature. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@Interceptors(AuditInterceptor.class)
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class LeaseDraftService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    public LeaseDraftService() {
    }

    LeaseDraftService(EntityManager entityManager, ManagerAccess managerAccess) {
        this.entityManager = entityManager;
        this.managerAccess = managerAccess;
    }

    public LeaseDto create(LeaseDraftRequest request) {
        validate(request);
        Bien bien = entityManager.find(Bien.class, request.bienId(), LockModeType.PESSIMISTIC_WRITE);
        if (bien == null) {
            throw new EntityNotFoundException("Property not found");
        }
        managerAccess.requireDirectPortfolio(bien);
        if (!Objects.equals(bien.getVersion(), request.expectedBienVersion())) {
            throw new OptimisticLockException("Property changed since it was loaded");
        }
        if (!"RESERVE".equals(bien.getStatut())) {
            throw new IllegalStateException("Property is not reserved for a candidate");
        }
        Candidature application = entityManager.find(Candidature.class, request.candidatureId());
        if (application == null || !Objects.equals(application.getBien().getId(), bien.getId())) {
            throw new EntityNotFoundException("Application not found for property");
        }
        if (!"RETENUE".equals(application.getStatut())
                || application.getDateLimiteSignature() == null
                || !application.getDateLimiteSignature().isAfter(LocalDateTime.now())) {
            throw new IllegalStateException("Selected offer has expired");
        }
        if (Boolean.TRUE.equals(application.getCandidat().getBloqueImpayes())) {
            throw new IllegalStateException("Candidate is blocked for unpaid rent");
        }
        if (count("SELECT COUNT(b) FROM Bail b WHERE b.reference = :value", "value",
                request.reference().trim()) > 0) {
            throw new IllegalArgumentException("Lease reference already exists");
        }
        if (count("SELECT COUNT(b) FROM Bail b WHERE b.candidature.id = :value", "value",
                application.getId()) > 0) {
            throw new IllegalStateException("Application already has a lease");
        }
        if (count("""
                SELECT COUNT(b) FROM Bail b WHERE b.bien.id = :value
                  AND b.statut IN ('EN_ATTENTE_SIGNATURE', 'ACTIF')
                """, "value", bien.getId()) > 0) {
            throw new IllegalStateException("Property already has a current lease");
        }

        Bail lease = new Bail();
        lease.setReference(request.reference().trim());
        lease.setBien(bien);
        lease.setCandidature(application);
        lease.setLocataire(application.getCandidat());
        lease.setDateDebut(request.dateDebut());
        lease.setDateFin(request.dateFin());
        lease.setLoyerMensuel(bien.getLoyerBase());
        lease.setChargesMensuelles(bien.getCharges());
        lease.setDepotGarantie(request.depotGarantie());
        lease.setIndiceRevision(request.indiceRevisionPercent());
        lease.setStatut("EN_ATTENTE_SIGNATURE");
        entityManager.persist(lease);
        entityManager.flush();
        return new LeaseDto(lease.getId(), lease.getReference(), bien.getId(), application.getId(),
                application.getCandidat().getId(), lease.getDateDebut(), lease.getDateFin(),
                lease.getLoyerMensuel(), lease.getChargesMensuelles(), lease.getDepotGarantie(),
                lease.getIndiceRevision(),
                lease.getStatut());
    }

    private long count(String query, String parameter, Object value) {
        return entityManager.createQuery(query, Long.class)
                .setParameter(parameter, value).getSingleResult();
    }

    private void validate(LeaseDraftRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.bienId() == null || request.bienId() <= 0
                || request.candidatureId() == null || request.candidatureId() <= 0
                || request.expectedBienVersion() == null || request.expectedBienVersion() < 0
                || request.reference() == null || request.reference().isBlank()
                || request.reference().trim().length() > 50
                || request.dateDebut() == null || request.dateFin() == null
                || !request.dateFin().isAfter(request.dateDebut())
                || invalidMoney(request.depotGarantie())
                || request.indiceRevisionPercent() == null
                || request.indiceRevisionPercent().signum() < 0
                || request.indiceRevisionPercent().compareTo(new BigDecimal("100")) > 0
                || request.indiceRevisionPercent().scale() > 3) {
            throw new IllegalArgumentException("Invalid lease draft details");
        }
    }

    private boolean invalidMoney(BigDecimal value) {
        return value == null || value.signum() < 0 || value.scale() > 2
                || value.precision() - value.scale() > 10;
    }
}
