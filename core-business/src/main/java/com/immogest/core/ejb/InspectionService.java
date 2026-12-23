package com.immogest.core.ejb;

import com.immogest.core.dto.InspectionCreateRequest;
import com.immogest.core.dto.InspectionDto;
import com.immogest.core.dto.InspectionLineRequest;
import com.immogest.core.dto.InspectionUpdateRequest;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.EtatDesLieux;
import com.immogest.core.entity.LigneEtatLieux;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceContext;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

/** F-13 entry and exit inspections, persisted room by room. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class InspectionService {
    private static final Set<String> CONDITIONS = Set.of("NEUF", "BON", "USAGE", "DEGRADE");

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    public InspectionService() {
    }

    InspectionService(EntityManager entityManager, ManagerAccess managerAccess) {
        this.entityManager = entityManager;
        this.managerAccess = managerAccess;
    }

    public InspectionDto create(InspectionCreateRequest request) {
        String type = validate(request);
        Bail lease = entityManager.find(Bail.class, request.bailId(), LockModeType.PESSIMISTIC_WRITE);
        if (lease == null) {
            throw new EntityNotFoundException("Lease not found");
        }
        entityManager.refresh(lease, LockModeType.PESSIMISTIC_WRITE);
        managerAccess.requireDirectPortfolio(lease.getBien());
        if (!Objects.equals(lease.getVersion(), request.expectedBailVersion())) {
            throw new OptimisticLockException("Lease changed since it was loaded");
        }
        if ("ENTREE".equals(type) && !"ACTIF".equals(lease.getStatut())
                || "SORTIE".equals(type) && !Set.of("ACTIF", "RESILIE").contains(lease.getStatut())) {
            throw new IllegalStateException("Lease status does not allow this inspection");
        }
        Long existing = entityManager.createQuery("""
                        SELECT COUNT(e) FROM EtatDesLieux e
                        WHERE e.bail.id = :leaseId AND e.typeEdl = :type
                        """, Long.class)
                .setParameter("leaseId", lease.getId())
                .setParameter("type", type)
                .getSingleResult();
        if (existing > 0) {
            throw new IllegalStateException("Inspection already exists for this lease and type");
        }
        entityManager.lock(lease, LockModeType.PESSIMISTIC_FORCE_INCREMENT);

        EtatDesLieux inspection = new EtatDesLieux();
        inspection.setBail(lease);
        inspection.setTypeEdl(type);
        inspection.setDateEdl(request.dateEdl());
        inspection.setObservations(trimOrNull(request.observations()));
        entityManager.persist(inspection);

        List<InspectionLineRequest> lines = persistLines(inspection, request.lignes());
        entityManager.flush();
        return new InspectionDto(inspection.getId(), lease.getId(), lease.getVersion(), type,
                inspection.getDateEdl(), inspection.getObservations(), List.copyOf(lines));
    }

    public InspectionDto update(InspectionUpdateRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.inspectionId() == null || request.inspectionId() <= 0
                || request.expectedBailVersion() == null || request.expectedBailVersion() < 0
                || request.dateEdl() == null) {
            throw new IllegalArgumentException("Invalid inspection details");
        }
        validateLines(request.lignes());
        List<Long> leaseIds = entityManager.createQuery(
                        "SELECT e.bail.id FROM EtatDesLieux e WHERE e.id = :id", Long.class)
                .setParameter("id", request.inspectionId()).getResultList();
        if (leaseIds.isEmpty()) {
            throw new EntityNotFoundException("Inspection not found");
        }
        Bail lease = entityManager.find(Bail.class, leaseIds.get(0), LockModeType.PESSIMISTIC_WRITE);
        if (lease == null) {
            throw new EntityNotFoundException("Lease not found");
        }
        entityManager.refresh(lease, LockModeType.PESSIMISTIC_WRITE);
        managerAccess.requireDirectPortfolio(lease.getBien());
        if (!Objects.equals(lease.getVersion(), request.expectedBailVersion())) {
            throw new OptimisticLockException("Lease changed since it was loaded");
        }
        EtatDesLieux inspection = entityManager.find(EtatDesLieux.class, request.inspectionId());
        if (inspection == null || !Objects.equals(inspection.getBail().getId(), lease.getId())) {
            throw new EntityNotFoundException("Inspection not found for lease");
        }
        entityManager.refresh(inspection);
        if (inspection.getCheminPdf() != null) {
            throw new IllegalStateException("Generated inspection PDF must be handled before editing");
        }
        entityManager.lock(lease, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        List<LigneEtatLieux> existing = entityManager.createQuery("""
                        SELECT l FROM LigneEtatLieux l WHERE l.etatDesLieux.id = :id
                        """, LigneEtatLieux.class)
                .setParameter("id", inspection.getId()).getResultList();
        for (LigneEtatLieux line : existing) {
            entityManager.remove(line);
        }
        inspection.setDateEdl(request.dateEdl());
        inspection.setObservations(trimOrNull(request.observations()));
        List<InspectionLineRequest> lines = persistLines(inspection, request.lignes());
        entityManager.flush();
        return new InspectionDto(inspection.getId(), lease.getId(), lease.getVersion(), inspection.getTypeEdl(),
                inspection.getDateEdl(), inspection.getObservations(), List.copyOf(lines));
    }

    private List<InspectionLineRequest> persistLines(EtatDesLieux inspection,
                                                     List<InspectionLineRequest> requested) {
        List<InspectionLineRequest> lines = new ArrayList<>();
        for (InspectionLineRequest line : requested) {
            LigneEtatLieux entity = new LigneEtatLieux();
            entity.setEtatDesLieux(inspection);
            entity.setPiece(line.piece().trim());
            entity.setElement(line.element().trim());
            entity.setEtat(line.etat().trim().toUpperCase(Locale.ROOT));
            entity.setCommentaire(trimOrNull(line.commentaire()));
            entityManager.persist(entity);
            lines.add(new InspectionLineRequest(entity.getPiece(), entity.getElement(),
                    entity.getEtat(), entity.getCommentaire()));
        }
        return lines;
    }

    public InspectionDto find(long inspectionId) {
        if (inspectionId <= 0) {
            throw new IllegalArgumentException("Invalid inspection ID");
        }
        EtatDesLieux inspection = entityManager.find(EtatDesLieux.class, inspectionId);
        if (inspection == null) {
            throw new EntityNotFoundException("Inspection not found");
        }
        managerAccess.requireDirectPortfolio(inspection.getBail().getBien());
        return dto(inspection);
    }

    public List<InspectionDto> listForLease(long leaseId) {
        if (leaseId <= 0) {
            throw new IllegalArgumentException("Invalid lease ID");
        }
        Bail lease = entityManager.find(Bail.class, leaseId);
        if (lease == null) {
            throw new EntityNotFoundException("Lease not found");
        }
        managerAccess.requireDirectPortfolio(lease.getBien());
        return entityManager.createQuery("""
                        SELECT e FROM EtatDesLieux e WHERE e.bail.id = :leaseId
                        ORDER BY e.dateEdl, e.id
                        """, EtatDesLieux.class)
                .setParameter("leaseId", leaseId)
                .getResultList().stream().map(this::dto).toList();
    }

    private InspectionDto dto(EtatDesLieux inspection) {
        List<InspectionLineRequest> lines = entityManager.createQuery("""
                        SELECT l FROM LigneEtatLieux l WHERE l.etatDesLieux.id = :inspectionId
                        ORDER BY l.piece, l.element, l.id
                        """, LigneEtatLieux.class)
                .setParameter("inspectionId", inspection.getId())
                .getResultList().stream()
                .map(l -> new InspectionLineRequest(l.getPiece(), l.getElement(),
                        l.getEtat(), l.getCommentaire()))
                .toList();
        return new InspectionDto(inspection.getId(), inspection.getBail().getId(),
                inspection.getBail().getVersion(),
                inspection.getTypeEdl(), inspection.getDateEdl(),
                inspection.getObservations(), lines);
    }

    private String validate(InspectionCreateRequest request) {
        Objects.requireNonNull(request, "request");
        if (request.bailId() == null || request.bailId() <= 0
                || request.expectedBailVersion() == null || request.expectedBailVersion() < 0
                || request.typeEdl() == null || request.dateEdl() == null) {
            throw new IllegalArgumentException("Invalid inspection details");
        }
        String type = request.typeEdl().trim().toUpperCase(Locale.ROOT);
        if (!Set.of("ENTREE", "SORTIE").contains(type)) {
            throw new IllegalArgumentException("Unknown inspection type");
        }
        validateLines(request.lignes());
        return type;
    }

    private void validateLines(List<InspectionLineRequest> lines) {
        if (lines == null || lines.isEmpty()) {
            throw new IllegalArgumentException("Inspection needs at least one line");
        }
        for (InspectionLineRequest line : lines) {
            if (line == null || invalidLabel(line.piece()) || invalidLabel(line.element())
                    || line.etat() == null
                    || !CONDITIONS.contains(line.etat().trim().toUpperCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Invalid inspection line");
            }
        }
    }

    private boolean invalidLabel(String value) {
        return value == null || value.isBlank() || value.trim().length() > 100;
    }

    private String trimOrNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
