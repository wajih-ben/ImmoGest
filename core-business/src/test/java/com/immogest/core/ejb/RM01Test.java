package com.immogest.core.ejb;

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

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RM01Test {
    private final EntityManager entityManager = mock(EntityManager.class);
    private final TypedQuery<Long> propertyQuery = mock(TypedQuery.class);
    private final TypedQuery<Candidature> waitingQuery = mock(TypedQuery.class);
    private final TypedQuery<Bail> leaseQuery = mock(TypedQuery.class);
    private final OfferExpirationService service = new OfferExpirationService(entityManager);
    private final LocalDateTime now = LocalDateTime.of(2030, 5, 12, 12, 0);
    private final Bien bien = new Appartement();
    private final Candidature expired = new Candidature();
    private final Candidature next = new Candidature();
    private final Candidat candidate = mock(Candidat.class);

    @BeforeEach
    void setup() throws Exception {
        setId(bien, Bien.class, 7L);
        bien.setStatut("RESERVE");
        bien.setLoyerBase(new BigDecimal("3000"));
        setId(expired, Candidature.class, 9L);
        expired.setBien(bien);
        expired.setStatut("RETENUE");
        expired.setDateLimiteSignature(now.minusMinutes(1));
        setId(next, Candidature.class, 10L);
        next.setBien(bien);
        next.setCandidat(candidate);
        next.setRevenusFoyer(new BigDecimal("10000"));
        next.setStatut("LISTE_ATTENTE");
        next.setRangAttente(1);
        when(entityManager.createQuery(anyString(), eq(Long.class))).thenReturn(propertyQuery);
        when(propertyQuery.setParameter(anyString(), any())).thenReturn(propertyQuery);
        when(propertyQuery.getResultList()).thenReturn(List.of(7L));
        when(entityManager.find(Bien.class, 7L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bien);
        when(entityManager.find(Candidature.class, 9L)).thenReturn(expired);
        when(entityManager.createQuery(anyString(), eq(Candidature.class))).thenReturn(waitingQuery);
        when(waitingQuery.setParameter(anyString(), any())).thenReturn(waitingQuery);
        when(waitingQuery.getResultList()).thenReturn(List.of(next));
        when(entityManager.createQuery(anyString(), eq(Bail.class))).thenReturn(leaseQuery);
        when(leaseQuery.setParameter(anyString(), any())).thenReturn(leaseQuery);
        when(leaseQuery.getResultList()).thenReturn(List.of());
    }

    @Test
    void promotesNextCandidateForFortyEightHours() {
        assertTrue(service.expire(9L, now));

        assertEquals("EXPIREE", expired.getStatut());
        assertEquals("RETENUE", next.getStatut());
        assertEquals(now.plusHours(48), next.getDateLimiteSignature());
        assertEquals("RESERVE", bien.getStatut());
        verify(entityManager).flush();
    }

    @Test
    void releasesPropertyWhenNoCandidateIsEligible() {
        when(candidate.getBloqueImpayes()).thenReturn(true);

        assertTrue(service.expire(9L, now));

        assertEquals("DISPONIBLE", bien.getStatut());
        assertEquals("LISTE_ATTENTE", next.getStatut());
    }

    @Test
    void repeatProcessingDoesNotPromoteAgain() {
        assertTrue(service.expire(9L, now));

        assertFalse(service.expire(9L, now));

        verify(entityManager).flush();
    }

    @Test
    void activeDeadlineIsNotExpired() {
        expired.setDateLimiteSignature(now.plusMinutes(1));

        assertFalse(service.expire(9L, now));

        verify(entityManager, never()).flush();
    }

    @Test
    void closesUnsignedLeaseDraftWhenOfferExpires() {
        Bail draft = new Bail();
        draft.setStatut("EN_ATTENTE_SIGNATURE");
        when(leaseQuery.getResultList()).thenReturn(List.of(draft));

        assertTrue(service.expire(9L, now));

        assertEquals("RESILIE", draft.getStatut());
    }

    private void setId(Object entity, Class<?> entityType, Long id) throws Exception {
        Field field = entityType.getDeclaredField("id");
        field.setAccessible(true);
        field.set(entity, id);
    }
}
