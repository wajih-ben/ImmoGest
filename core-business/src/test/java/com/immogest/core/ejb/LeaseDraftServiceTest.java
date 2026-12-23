package com.immogest.core.ejb;

import com.immogest.core.dto.LeaseDraftRequest;
import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidat;
import com.immogest.core.entity.Candidature;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LeaseDraftServiceTest {
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ManagerAccess access = mock(ManagerAccess.class);
    private final TypedQuery<Long> countQuery = mock(TypedQuery.class);
    private final Bien bien = mock(Appartement.class);
    private final Candidature application = mock(Candidature.class);
    private final Candidat candidate = mock(Candidat.class);
    private final LeaseDraftService service = new LeaseDraftService(entityManager, access);
    private final LeaseDraftRequest request = new LeaseDraftRequest(7L, 9L, 0,
            "BAIL-1", LocalDate.of(2030, 6, 1), LocalDate.of(2031, 5, 31),
            new BigDecimal("6000"), new BigDecimal("3.000"));

    @BeforeEach
    void setup() {
        when(entityManager.find(Bien.class, 7L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bien);
        when(bien.getId()).thenReturn(7L);
        when(bien.getVersion()).thenReturn(0);
        when(bien.getStatut()).thenReturn("RESERVE");
        when(bien.getLoyerBase()).thenReturn(new BigDecimal("3000"));
        when(bien.getCharges()).thenReturn(new BigDecimal("200"));
        when(entityManager.find(Candidature.class, 9L)).thenReturn(application);
        when(application.getBien()).thenReturn(bien);
        when(application.getId()).thenReturn(9L);
        when(application.getCandidat()).thenReturn(candidate);
        when(application.getStatut()).thenReturn("RETENUE");
        when(application.getDateLimiteSignature()).thenReturn(LocalDateTime.now().plusHours(2));
        when(candidate.getId()).thenReturn(4L);
        when(entityManager.createQuery(anyString(), eq(Long.class))).thenReturn(countQuery);
        when(countQuery.setParameter(anyString(), any())).thenReturn(countQuery);
        when(countQuery.getSingleResult()).thenReturn(0L);
    }

    @Test
    void createsUnsignedLeaseFromRetainedApplication() {
        assertEquals("EN_ATTENTE_SIGNATURE", service.create(request).statut());

        ArgumentCaptor<Bail> created = ArgumentCaptor.forClass(Bail.class);
        verify(entityManager).persist(created.capture());
        assertSame(application, created.getValue().getCandidature());
        assertSame(candidate, created.getValue().getLocataire());
        assertEquals(new BigDecimal("3000"), created.getValue().getLoyerMensuel());
        assertEquals(new BigDecimal("200"), created.getValue().getChargesMensuelles());
        assertEquals(new BigDecimal("3.000"), created.getValue().getIndiceRevision());
        verify(entityManager).flush();
    }

    @Test
    void rejectsExpiredOfferBeforeWriting() {
        when(application.getDateLimiteSignature()).thenReturn(LocalDateTime.now().minusMinutes(1));

        assertThrows(IllegalStateException.class, () -> service.create(request));

        verify(entityManager, never()).persist(any(Bail.class));
    }

    @Test
    void rejectsDuplicateCurrentLease() {
        when(countQuery.getSingleResult()).thenReturn(0L, 0L, 1L);

        assertThrows(IllegalStateException.class, () -> service.create(request));

        verify(entityManager, never()).persist(any(Bail.class));
    }
}
