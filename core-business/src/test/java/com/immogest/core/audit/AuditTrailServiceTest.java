package com.immogest.core.audit;

import com.immogest.core.entity.JournalAudit;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** La trace d'un refus doit etre ecrite en transaction separee (REQUIRES_NEW). */
class AuditTrailServiceTest {

    @Test
    void recordPersistsEntryAndFlushes() {
        EntityManager em = mock(EntityManager.class);
        AuditTrailService service = new AuditTrailService(em);

        service.record("manager-sub", "ACCES_REFUSE", "BIEN", 42L, "S-07: outside portfolio");

        ArgumentCaptor<JournalAudit> captor = ArgumentCaptor.forClass(JournalAudit.class);
        verify(em).persist(captor.capture());
        verify(em).flush();
        JournalAudit entry = captor.getValue();
        assertEquals("manager-sub", entry.getUtilisateurLogin());
        assertEquals("ACCES_REFUSE", entry.getAction());
        assertEquals("BIEN", entry.getEntite());
        assertEquals(42L, entry.getEntiteId());
        assertEquals("internal", entry.getAdresseIp());
    }

    @Test
    void recordRunsInNewTransaction() throws Exception {
        TransactionAttribute attribute = AuditTrailService.class
                .getMethod("record", String.class, String.class, String.class, Long.class, String.class)
                .getAnnotation(TransactionAttribute.class);
        assertNotNull(attribute);
        assertEquals(TransactionAttributeType.REQUIRES_NEW, attribute.value());
    }
}
