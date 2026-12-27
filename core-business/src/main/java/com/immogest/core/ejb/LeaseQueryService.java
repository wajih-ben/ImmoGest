package com.immogest.core.ejb;

import com.immogest.core.audit.AuditInterceptor;
import com.immogest.core.dto.LeaseDetailsDto;
import com.immogest.core.entity.Bail;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.interceptor.Interceptors;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;

/** Reads only leases in the authenticated manager's direct portfolio. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@Interceptors(AuditInterceptor.class)
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class LeaseQueryService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    public LeaseDetailsDto get(long leaseId) {
        if (leaseId <= 0) {
            throw new IllegalArgumentException("Invalid lease ID");
        }
        Bail lease = entityManager.find(Bail.class, leaseId);
        if (lease == null) {
            throw new EntityNotFoundException("Lease not found");
        }
        managerAccess.requireDirectPortfolio(lease.getBien());
        return new LeaseDetailsDto(lease.getId(), lease.getReference(), lease.getBien().getId(),
                lease.getCandidature() == null ? null : lease.getCandidature().getId(),
                lease.getLocataire().getId(), lease.getDateDebut(), lease.getDateFin(),
                lease.getLoyerMensuel(), lease.getChargesMensuelles(), lease.getDepotGarantie(),
                lease.getIndiceRevision(), lease.getStatut(), lease.getVersion());
    }
}
