package com.immogest.core.ejb;

import com.immogest.core.dto.DownloadDto;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.DocumentBien;
import com.immogest.core.entity.EtatDesLieux;
import com.immogest.core.storage.DocumentStorage;
import jakarta.annotation.security.RolesAllowed;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityNotFoundException;
import jakarta.persistence.PersistenceContext;

import java.nio.file.Path;
import java.util.Set;

/** Authorized downloads; private filesystem paths never leave the service. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
public class PrivateDocumentService {
    private static final Set<String> MIME_TYPES = Set.of("application/pdf", "image/jpeg", "image/png");

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @EJB
    private ManagerAccess managerAccess;

    @Inject
    private DocumentStorage storage;

    public PrivateDocumentService() {
    }

    PrivateDocumentService(EntityManager entityManager, ManagerAccess managerAccess,
                           DocumentStorage storage) {
        this.entityManager = entityManager;
        this.managerAccess = managerAccess;
        this.storage = storage;
    }

    public DownloadDto propertyDocument(long documentId) {
        if (documentId <= 0) {
            throw new IllegalArgumentException("Invalid document ID");
        }
        DocumentBien document = entityManager.find(DocumentBien.class, documentId);
        if (document == null) {
            throw new EntityNotFoundException("Document not found");
        }
        managerAccess.requireDirectPortfolio(document.getBien());
        if (!MIME_TYPES.contains(document.getTypeMime()) || document.getTailleOctets() == null) {
            throw new IllegalStateException("Invalid document metadata");
        }
        byte[] content = storage.read(Path.of(document.getCheminStockage()), document.getTailleOctets());
        return new DownloadDto(safeName(document.getNomOriginal()), document.getTypeMime(), content);
    }

    public DownloadDto leasePdf(long leaseId) {
        if (leaseId <= 0) {
            throw new IllegalArgumentException("Invalid lease ID");
        }
        Bail lease = entityManager.find(Bail.class, leaseId);
        if (lease == null) {
            throw new EntityNotFoundException("Lease not found");
        }
        managerAccess.requireDirectPortfolio(lease.getBien());
        if (lease.getCheminPdf() == null) {
            throw new EntityNotFoundException("Lease PDF not found");
        }
        return new DownloadDto("bail-" + leaseId + ".pdf", "application/pdf",
                storage.read(Path.of(lease.getCheminPdf()), -1));
    }

    public DownloadDto inspectionPdf(long inspectionId) {
        if (inspectionId <= 0) {
            throw new IllegalArgumentException("Invalid inspection ID");
        }
        EtatDesLieux inspection = entityManager.find(EtatDesLieux.class, inspectionId);
        if (inspection == null) {
            throw new EntityNotFoundException("Inspection not found");
        }
        managerAccess.requireDirectPortfolio(inspection.getBail().getBien());
        if (inspection.getCheminPdf() == null) {
            throw new EntityNotFoundException("Inspection PDF not found");
        }
        return new DownloadDto("etat-des-lieux-" + inspectionId + ".pdf", "application/pdf",
                storage.read(Path.of(inspection.getCheminPdf()), -1));
    }

    private String safeName(String original) {
        if (original == null) {
            return "document";
        }
        String normalized = original.replace('\\', '/');
        String fileName = normalized.substring(normalized.lastIndexOf('/') + 1)
                .replace('\r', '_').replace('\n', '_').replace('"', '_').trim();
        return fileName.isEmpty() ? "document" : fileName;
    }
}
