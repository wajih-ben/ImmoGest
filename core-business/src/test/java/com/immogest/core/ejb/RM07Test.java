package com.immogest.core.ejb;

import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidat;
import com.immogest.core.entity.Candidature;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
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

class RM07Test {
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ManagerAccess access = mock(ManagerAccess.class);
    private final TypedQuery<Candidature> waitingQuery = mock(TypedQuery.class);
    private final Bien bien = new Appartement();
    private final Candidat candidate = mock(Candidat.class);
    private final Candidature selected = new Candidature();
    private final PropertyAssignmentService service = new PropertyAssignmentService(entityManager, access);

    @BeforeEach
    void setup() throws Exception {
        setIdAndVersion(bien, Bien.class, "id", 7L);
        setIdAndVersion(bien, Bien.class, "version", 0);
        setIdAndVersion(selected, Candidature.class, "id", 9L);
        selected.setBien(bien);
        selected.setCandidat(candidate);
        selected.setRevenusFoyer(new BigDecimal("10000"));
        selected.setStatut("SOUMISE");
        bien.setLoyerBase(new BigDecimal("3000"));
        when(candidate.getId()).thenReturn(4L);
        when(entityManager.find(Bien.class, 7L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(bien);
        when(entityManager.find(Candidature.class, 9L)).thenReturn(selected);
        when(entityManager.createQuery(anyString(), eq(Candidature.class))).thenReturn(waitingQuery);
        when(waitingQuery.setParameter(anyString(), any())).thenReturn(waitingQuery);
        when(waitingQuery.getResultList()).thenReturn(List.of());
    }

    @Test
    void reservesPropertyAndRejectsSecondAssignment() {
        assertEquals(9L, service.assign(7L, 9L, 0).candidatureId());
        assertEquals("RESERVE", bien.getStatut());
        assertEquals("RETENUE", selected.getStatut());
        assertEquals(72, java.time.Duration.between(
                selected.getDateProposition(), selected.getDateLimiteSignature()).toHours());

        assertThrows(IllegalStateException.class, () -> service.assign(7L, 9L, 0));
        verify(entityManager).flush();
        verify(access, org.mockito.Mockito.times(2)).requireDirectPortfolio(bien);
    }

    @Test
    void staleVersionRejectsAssignmentBeforeReadingApplication() throws Exception {
        setIdAndVersion(bien, Bien.class, "version", 1);

        assertThrows(OptimisticLockException.class, () -> service.assign(7L, 9L, 0));

        verify(entityManager, never()).find(Candidature.class, 9L);
    }

    @Test
    void rejectsCandidateBlockedForUnpaidRent() {
        when(candidate.getBloqueImpayes()).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.assign(7L, 9L, 0));

        assertEquals("DISPONIBLE", bien.getStatut());
    }

    @Test
    void keepsExistingWaitingOrderAndRanksNewApplicationsAfterIt() throws Exception {
        Candidature waiting = new Candidature();
        setIdAndVersion(waiting, Candidature.class, "id", 10L);
        waiting.setStatut("LISTE_ATTENTE");
        waiting.setRangAttente(2);
        Candidature submitted = new Candidature();
        setIdAndVersion(submitted, Candidature.class, "id", 11L);
        submitted.setStatut("SOUMISE");
        when(waitingQuery.getResultList()).thenReturn(List.of(submitted, waiting));

        assertEquals(2, service.assign(7L, 9L, 0).waitingCount());

        assertEquals(1, waiting.getRangAttente());
        assertEquals(2, submitted.getRangAttente());
        assertEquals("LISTE_ATTENTE", submitted.getStatut());
    }

    private void setIdAndVersion(Object target, Class<?> type, String name, Object value) throws Exception {
        Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
