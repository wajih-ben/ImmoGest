package com.immogest.core.ejb;

import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.DocumentBien;
import com.immogest.core.entity.EtatDesLieux;
import com.immogest.core.storage.DocumentStorage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PrivateDocumentServiceTest {
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ManagerAccess access = mock(ManagerAccess.class);
    private final DocumentStorage storage = mock(DocumentStorage.class);
    private final PrivateDocumentService service = new PrivateDocumentService(entityManager, access, storage);
    private final Bien bien = mock(Bien.class);

    @Test
    void downloadsPropertyDocumentWithoutExposingStoragePath() {
        DocumentBien document = mock(DocumentBien.class);
        byte[] content = "%PDF-1.4".getBytes();
        when(entityManager.find(DocumentBien.class, 12L)).thenReturn(document);
        when(document.getBien()).thenReturn(bien);
        when(document.getTypeMime()).thenReturn("application/pdf");
        when(document.getTailleOctets()).thenReturn((long) content.length);
        when(document.getCheminStockage()).thenReturn("private/random.pdf");
        when(document.getNomOriginal()).thenReturn("..\\contract.pdf");
        when(storage.read(Path.of("private/random.pdf"), content.length)).thenReturn(content);

        var download = service.propertyDocument(12L);

        assertEquals("contract.pdf", download.fileName());
        assertArrayEquals(content, download.content());
        verify(access).requireDirectPortfolio(bien);
    }

    @Test
    void deniesOtherPortfolioBeforeReadingPropertyFile() {
        DocumentBien document = mock(DocumentBien.class);
        when(entityManager.find(DocumentBien.class, 12L)).thenReturn(document);
        when(document.getBien()).thenReturn(bien);
        doThrow(new SecurityException("Outside portfolio")).when(access).requireDirectPortfolio(bien);

        assertThrows(SecurityException.class, () -> service.propertyDocument(12L));

        verify(storage, never()).read(any(), anyLong());
    }

    @Test
    void downloadsGeneratedLeasePdfForAuthorizedManager() {
        Bail lease = mock(Bail.class);
        when(entityManager.find(Bail.class, 5L)).thenReturn(lease);
        when(lease.getBien()).thenReturn(bien);
        when(lease.getCheminPdf()).thenReturn("private/lease.pdf");
        when(storage.read(Path.of("private/lease.pdf"), -1)).thenReturn(new byte[] {1, 2});

        assertEquals("bail-5.pdf", service.leasePdf(5L).fileName());

        verify(access).requireDirectPortfolio(bien);
    }

    @Test
    void downloadsGeneratedInspectionPdfForAuthorizedManager() {
        EtatDesLieux inspection = mock(EtatDesLieux.class);
        Bail lease = mock(Bail.class);
        when(entityManager.find(EtatDesLieux.class, 3L)).thenReturn(inspection);
        when(inspection.getBail()).thenReturn(lease);
        when(lease.getBien()).thenReturn(bien);
        when(inspection.getCheminPdf()).thenReturn("private/inspection.pdf");
        when(storage.read(Path.of("private/inspection.pdf"), -1)).thenReturn(new byte[] {1, 2});

        assertEquals("etat-des-lieux-3.pdf", service.inspectionPdf(3L).fileName());

        verify(access).requireDirectPortfolio(bien);
    }
}
