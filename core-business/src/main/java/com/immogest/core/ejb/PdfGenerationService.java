package com.immogest.core.ejb;

import com.immogest.core.dto.GeneratedPdfDto;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.EtatDesLieux;
import com.immogest.core.entity.LigneEtatLieux;
import com.immogest.core.storage.DocumentStorage;
import com.immogest.core.storage.PdfTextRenderer;
import com.immogest.core.storage.StoredDocument;
import jakarta.annotation.Resource;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

/** F-14 writes private PDFs for active leases and recorded inspections. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class PdfGenerationService {
    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    @Inject
    private PdfTextRenderer renderer;

    @Inject
    private DocumentStorage storage;

    @Resource
    private TransactionSynchronizationRegistry transactions;

    public PdfGenerationService() {
    }

    PdfGenerationService(EntityManager entityManager, ManagerAccess managerAccess,
                         PdfTextRenderer renderer, DocumentStorage storage,
                         TransactionSynchronizationRegistry transactions) {
        this.entityManager = entityManager;
        this.managerAccess = managerAccess;
        this.renderer = renderer;
        this.storage = storage;
        this.transactions = transactions;
    }

    public GeneratedPdfDto generateLease(long leaseId) {
        if (leaseId <= 0) {
            throw new IllegalArgumentException("Invalid lease ID");
        }
        Bail lease = entityManager.find(Bail.class, leaseId, LockModeType.PESSIMISTIC_WRITE);
        if (lease == null) {
            throw new EntityNotFoundException("Lease not found");
        }
        entityManager.refresh(lease, LockModeType.PESSIMISTIC_WRITE);
        managerAccess.requireDirectPortfolio(lease.getBien());
        if (!"ACTIF".equals(lease.getStatut())) {
            throw new IllegalStateException("Only active leases can have a final PDF");
        }
        if (lease.getCheminPdf() != null) {
            throw new IllegalStateException("Lease PDF already exists");
        }
        List<String> text = List.of(
                "SYNTHÈSE DU BAIL DE LOCATION",
                "Référence : " + lease.getReference(),
                "Bien: " + lease.getBien().getReference(),
                "Locataire: " + lease.getLocataire().getPrenom() + " " + lease.getLocataire().getNom(),
                "Début : " + lease.getDateDebut() + " - Fin : " + lease.getDateFin(),
                "Loyer mensuel: " + lease.getLoyerMensuel() + " MAD",
                "Charges mensuelles: " + lease.getChargesMensuelles() + " MAD",
                "Dépôt de garantie : " + lease.getDepotGarantie() + " MAD");
        byte[] pdf = renderer.render(text);
        StoredDocument saved = storage.save(new ByteArrayInputStream(pdf),
                "bail-" + leaseId + ".pdf", "application/pdf");
        return link(saved, leaseId, () -> lease.setCheminPdf(saved.path().toString()));
    }

    public GeneratedPdfDto generateInspection(long inspectionId) {
        if (inspectionId <= 0) {
            throw new IllegalArgumentException("Invalid inspection ID");
        }
        List<Long> leaseIds = entityManager.createQuery(
                        "SELECT e.bail.id FROM EtatDesLieux e WHERE e.id = :id", Long.class)
                .setParameter("id", inspectionId).getResultList();
        if (leaseIds.isEmpty()) {
            throw new EntityNotFoundException("Inspection not found");
        }
        Bail lease = entityManager.find(Bail.class, leaseIds.get(0), LockModeType.PESSIMISTIC_WRITE);
        if (lease == null) {
            throw new EntityNotFoundException("Lease not found");
        }
        entityManager.refresh(lease, LockModeType.PESSIMISTIC_WRITE);
        managerAccess.requireDirectPortfolio(lease.getBien());
        EtatDesLieux inspection = entityManager.find(EtatDesLieux.class, inspectionId);
        if (inspection == null || !lease.getId().equals(inspection.getBail().getId())) {
            throw new EntityNotFoundException("Inspection not found for lease");
        }
        entityManager.refresh(inspection);
        if (inspection.getCheminPdf() != null) {
            throw new IllegalStateException("Inspection PDF already exists");
        }
        List<LigneEtatLieux> lines = entityManager.createQuery("""
                        SELECT l FROM LigneEtatLieux l WHERE l.etatDesLieux.id = :id
                        ORDER BY l.piece, l.element, l.id
                        """, LigneEtatLieux.class)
                .setParameter("id", inspectionId).getResultList();
        List<String> text = new ArrayList<>();
        text.add("ÉTAT DES LIEUX - " + inspection.getTypeEdl());
        text.add("Bail: " + lease.getReference());
        text.add("Date: " + inspection.getDateEdl());
        if (inspection.getObservations() != null) {
            text.add("Observations: " + inspection.getObservations());
        }
        for (LigneEtatLieux line : lines) {
            text.add(line.getPiece() + " - " + line.getElement() + " : " + line.getEtat());
            if (line.getCommentaire() != null) {
                text.add("  " + line.getCommentaire());
            }
        }
        byte[] pdf = renderer.render(text);
        StoredDocument saved = storage.save(new ByteArrayInputStream(pdf),
                "etat-des-lieux-" + inspectionId + ".pdf", "application/pdf");
        return link(saved, inspectionId, () -> {
            entityManager.lock(lease, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
            inspection.setCheminPdf(saved.path().toString());
        });
    }

    private GeneratedPdfDto link(StoredDocument saved, long entityId, Runnable setPath) {
        try {
            if (saved.path().toString().length() > 500) {
                throw new IllegalArgumentException("Storage path exceeds database column length");
            }
            setPath.run();
            entityManager.flush();
            transactions.registerInterposedSynchronization(new Synchronization() {
                @Override
                public void beforeCompletion() {
                }

                @Override
                public void afterCompletion(int status) {
                    if (status != Status.STATUS_COMMITTED) {
                        storage.delete(saved);
                    }
                }
            });
            return new GeneratedPdfDto(entityId, saved.originalName(), saved.size());
        } catch (RuntimeException failure) {
            storage.delete(saved);
            throw failure;
        }
    }
}
