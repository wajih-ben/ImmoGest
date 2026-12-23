package com.immogest.core.ejb;

import com.immogest.core.dto.DocumentBienDto;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.DocumentBien;
import com.immogest.core.repository.BienRepository;
import com.immogest.core.storage.DocumentStorage;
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
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;

import java.io.InputStream;
import java.time.LocalDate;
import java.util.Locale;
import java.util.List;

/** F-04 property document upload and metadata persistence. */
@Stateless
@RolesAllowed("GESTIONNAIRE")
@TransactionAttribute(TransactionAttributeType.REQUIRED)
public class DocumentBienService {
    @EJB
    private BienRepository repository;

    @EJB
    private ManagerAccess managerAccess;

    @Inject
    private DocumentStorage storage;

    @PersistenceContext(unitName = "immogestPU")
    private EntityManager entityManager;

    @Resource
    private TransactionSynchronizationRegistry transactions;

    public DocumentBienService() {
    }

    DocumentBienService(BienRepository repository, ManagerAccess managerAccess,
                        DocumentStorage storage, EntityManager entityManager,
                        TransactionSynchronizationRegistry transactions) {
        this.repository = repository;
        this.managerAccess = managerAccess;
        this.storage = storage;
        this.entityManager = entityManager;
        this.transactions = transactions;
    }

    public DocumentBienDto upload(long bienId, InputStream input, String originalName,
                                  String declaredMime, String category, LocalDate expiration) {
        String safeCategory = category(category, expiration);
        Bien bien = repository.findById(bienId)
                .orElseThrow(() -> new EntityNotFoundException("Property not found"));
        managerAccess.requireDirectPortfolio(bien);
        if ("ARCHIVE".equals(bien.getStatut())) {
            throw new IllegalStateException("Cannot add a document to an archived property");
        }

        StoredDocument saved = storage.save(input, originalName, declaredMime);
        try {
            if ("PHOTO".equals(safeCategory) && !saved.mimeType().startsWith("image/")
                    || "BAIL_SIGNE".equals(safeCategory) && !"application/pdf".equals(saved.mimeType())) {
                throw new IllegalArgumentException("File type does not match document category");
            }
            if (saved.path().toString().length() > 500) {
                throw new IllegalArgumentException("Storage path exceeds database column length");
            }
            DocumentBien document = new DocumentBien();
            document.setBien(bien);
            document.setCategorie(safeCategory);
            document.setNomOriginal(saved.originalName());
            document.setCheminStockage(saved.path().toString());
            document.setTypeMime(saved.mimeType());
            document.setTailleOctets(saved.size());
            document.setDateExpiration(expiration);
            entityManager.persist(document);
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
            return new DocumentBienDto(document.getId(), bien.getId(), safeCategory,
                    saved.originalName(), saved.mimeType(), saved.size(), expiration);
        } catch (RuntimeException exception) {
            storage.delete(saved);
            throw exception;
        }
    }

    public List<DocumentBienDto> listForProperty(long bienId) {
        if (bienId <= 0) {
            throw new IllegalArgumentException("Invalid property ID");
        }
        Bien bien = repository.findById(bienId)
                .orElseThrow(() -> new EntityNotFoundException("Property not found"));
        managerAccess.requireDirectPortfolio(bien);
        return entityManager.createQuery("""
                        SELECT d FROM DocumentBien d WHERE d.bien.id = :bienId
                        ORDER BY d.createdAt DESC, d.id DESC
                        """, DocumentBien.class)
                .setParameter("bienId", bienId).getResultList().stream()
                .map(d -> new DocumentBienDto(d.getId(), bienId, d.getCategorie(),
                        d.getNomOriginal(), d.getTypeMime(), d.getTailleOctets(), d.getDateExpiration()))
                .toList();
    }

    private String category(String category, LocalDate expiration) {
        if (category == null) {
            throw new IllegalArgumentException("Document category is required");
        }
        String value = category.trim().toUpperCase(Locale.ROOT);
        if (!value.equals("DIAGNOSTIC") && !value.equals("PHOTO") && !value.equals("BAIL_SIGNE")) {
            throw new IllegalArgumentException("Unknown document category");
        }
        if (value.equals("DIAGNOSTIC") && expiration == null) {
            throw new IllegalArgumentException("Diagnostic expiration date is required");
        }
        if (!value.equals("DIAGNOSTIC") && expiration != null) {
            throw new IllegalArgumentException("Expiration date is only for diagnostics");
        }
        return value;
    }
}
