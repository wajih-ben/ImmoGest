package com.immogest.core.ejb;

import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidat;
import com.immogest.core.entity.EtatDesLieux;
import com.immogest.core.entity.LigneEtatLieux;
import com.immogest.core.storage.DocumentStorage;
import com.immogest.core.storage.PdfTextRenderer;
import com.immogest.core.storage.StoredDocument;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import jakarta.transaction.Status;
import jakarta.transaction.Synchronization;
import jakarta.transaction.TransactionSynchronizationRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.InputStream;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PdfGenerationServiceTest {
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ManagerAccess access = mock(ManagerAccess.class);
    private final PdfTextRenderer renderer = mock(PdfTextRenderer.class);
    private final DocumentStorage storage = mock(DocumentStorage.class);
    private final TransactionSynchronizationRegistry transactions = mock(TransactionSynchronizationRegistry.class);
    private final Bail lease = mock(Bail.class);
    private final Bien bien = mock(Bien.class);
    private final Candidat candidate = mock(Candidat.class);
    private final StoredDocument saved = new StoredDocument(Path.of("private/generated.pdf"),
            "bail-5.pdf", "application/pdf", 25);
    private final PdfGenerationService service = new PdfGenerationService(
            entityManager, access, renderer, storage, transactions);

    @BeforeEach
    void setup() {
        when(entityManager.find(Bail.class, 5L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(lease);
        when(lease.getId()).thenReturn(5L);
        when(lease.getBien()).thenReturn(bien);
        when(bien.getReference()).thenReturn("APT-1");
        when(lease.getLocataire()).thenReturn(candidate);
        when(lease.getReference()).thenReturn("BAIL-1");
        when(lease.getStatut()).thenReturn("ACTIF");
        when(lease.getDateDebut()).thenReturn(LocalDate.of(2030, 6, 1));
        when(lease.getDateFin()).thenReturn(LocalDate.of(2031, 5, 31));
        when(renderer.render(any())).thenReturn("%PDF-1.7".getBytes());
        when(storage.save(any(InputStream.class), anyString(), eq("application/pdf"))).thenReturn(saved);
    }

    @Test
    void storesLeasePdfAndDeletesItOnRollback() {
        assertEquals(25, service.generateLease(5L).sizeBytes());

        verify(access).requireDirectPortfolio(bien);
        verify(lease).setCheminPdf(saved.path().toString());
        ArgumentCaptor<Synchronization> callback = ArgumentCaptor.forClass(Synchronization.class);
        verify(transactions).registerInterposedSynchronization(callback.capture());
        callback.getValue().afterCompletion(Status.STATUS_ROLLEDBACK);
        verify(storage).delete(saved);
    }

    @Test
    void refusesFinalPdfForUnsignedLease() {
        when(lease.getStatut()).thenReturn("EN_ATTENTE_SIGNATURE");

        assertThrows(IllegalStateException.class, () -> service.generateLease(5L));

        verify(storage, never()).save(any(), anyString(), anyString());
    }

    @Test
    void inspectionPdfIncludesStoredRoomLines() {
        TypedQuery<Long> leaseIdQuery = mock(TypedQuery.class);
        TypedQuery<LigneEtatLieux> linesQuery = mock(TypedQuery.class);
        EtatDesLieux inspection = mock(EtatDesLieux.class);
        LigneEtatLieux line = mock(LigneEtatLieux.class);
        when(entityManager.createQuery(anyString(), eq(Long.class))).thenReturn(leaseIdQuery);
        when(leaseIdQuery.setParameter(anyString(), any())).thenReturn(leaseIdQuery);
        when(leaseIdQuery.getResultList()).thenReturn(List.of(5L));
        when(entityManager.find(EtatDesLieux.class, 12L)).thenReturn(inspection);
        when(inspection.getBail()).thenReturn(lease);
        when(inspection.getTypeEdl()).thenReturn("ENTREE");
        when(inspection.getDateEdl()).thenReturn(LocalDate.of(2030, 6, 1));
        when(entityManager.createQuery(anyString(), eq(LigneEtatLieux.class))).thenReturn(linesQuery);
        when(linesQuery.setParameter(anyString(), any())).thenReturn(linesQuery);
        when(linesQuery.getResultList()).thenReturn(List.of(line));
        when(line.getPiece()).thenReturn("Kitchen");
        when(line.getElement()).thenReturn("Walls");
        when(line.getEtat()).thenReturn("BON");

        service.generateInspection(12L);

        ArgumentCaptor<List<String>> content = ArgumentCaptor.forClass(List.class);
        verify(renderer).render(content.capture());
        assertEquals(true, content.getValue().contains("Kitchen - Walls : BON"));
        verify(inspection).setCheminPdf(saved.path().toString());
    }
}
