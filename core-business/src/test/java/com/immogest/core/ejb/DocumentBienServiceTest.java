package com.immogest.core.ejb;

import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.DocumentBien;
import com.immogest.core.repository.BienRepository;
import com.immogest.core.storage.DocumentStorage;
import com.immogest.core.storage.StoredDocument;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.ByteArrayInputStream;
import java.nio.file.Path;
import java.util.Optional;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class DocumentBienServiceTest {
    @Test
    void removesUploadedFileIfTheTransactionRollsBack() {
        BienRepository repository = mock(BienRepository.class);
        ManagerAccess access = mock(ManagerAccess.class);
        DocumentStorage storage = mock(DocumentStorage.class);
        EntityManager entityManager = mock(EntityManager.class);
        TransactionSynchronizationRegistry transactions = mock(TransactionSynchronizationRegistry.class);
        Appartement bien = new Appartement();
        when(repository.findById(42L)).thenReturn(Optional.of(bien));
        StoredDocument stored = new StoredDocument(Path.of("data/uploads/random.pdf"),
                "contract.pdf", "application/pdf", 10);
        when(storage.save(any(), any(), any())).thenReturn(stored);

        DocumentBienService service = new DocumentBienService(
                repository, access, storage, entityManager, transactions);
        service.upload(42L, new ByteArrayInputStream(new byte[0]),
                "contract.pdf", "application/pdf", "BAIL_SIGNE", null);

        ArgumentCaptor<DocumentBien> metadata = ArgumentCaptor.forClass(DocumentBien.class);
        verify(entityManager).persist(metadata.capture());
        assertEquals(stored.path().toString(), metadata.getValue().getCheminStockage());
        ArgumentCaptor<Synchronization> callback = ArgumentCaptor.forClass(Synchronization.class);
        verify(transactions).registerInterposedSynchronization(callback.capture());
        callback.getValue().afterCompletion(Status.STATUS_ROLLEDBACK);
        verify(storage).delete(stored);
    }

    @Test
    void removesUploadedFileWhenMetadataPersistenceFails() {
        BienRepository repository = mock(BienRepository.class);
        ManagerAccess access = mock(ManagerAccess.class);
        DocumentStorage storage = mock(DocumentStorage.class);
        EntityManager entityManager = mock(EntityManager.class);
        TransactionSynchronizationRegistry transactions = mock(TransactionSynchronizationRegistry.class);
        when(repository.findById(42L)).thenReturn(Optional.of(new Appartement()));
        StoredDocument stored = new StoredDocument(Path.of("data/uploads/random.pdf"),
                "contract.pdf", "application/pdf", 10);
        when(storage.save(any(), any(), any())).thenReturn(stored);
        doThrow(new IllegalStateException("Database unavailable")).when(entityManager).flush();

        DocumentBienService service = new DocumentBienService(
                repository, access, storage, entityManager, transactions);
        assertThrows(IllegalStateException.class,
                () -> service.upload(42L, new ByteArrayInputStream(new byte[0]),
                        "contract.pdf", "application/pdf", "BAIL_SIGNE", null));
        verify(storage).delete(stored);
    }

    @Test
    void listsMetadataWithoutStoragePathAfterPortfolioCheck() {
        BienRepository repository = mock(BienRepository.class);
        ManagerAccess access = mock(ManagerAccess.class);
        EntityManager entityManager = mock(EntityManager.class);
        TypedQuery<DocumentBien> query = mock(TypedQuery.class);
        Appartement bien = new Appartement();
        DocumentBien document = new DocumentBien();
        document.setCheminStockage("private/secret.pdf");
        document.setNomOriginal("report.pdf");
        document.setCategorie("DIAGNOSTIC");
        document.setTypeMime("application/pdf");
        document.setTailleOctets(12L);
        when(repository.findById(42L)).thenReturn(Optional.of(bien));
        when(entityManager.createQuery(any(String.class), org.mockito.ArgumentMatchers.eq(DocumentBien.class)))
                .thenReturn(query);
        when(query.setParameter("bienId", 42L)).thenReturn(query);
        when(query.getResultList()).thenReturn(List.of(document));

        DocumentBienService service = new DocumentBienService(repository, access,
                mock(DocumentStorage.class), entityManager, mock(TransactionSynchronizationRegistry.class));
        var result = service.listForProperty(42L);

        verify(access).requireDirectPortfolio(bien);
        assertEquals("report.pdf", result.get(0).nomOriginal());
        assertEquals(42L, result.get(0).bienId());
    }
}
