package com.immogest.core.ejb;

import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.Candidat;
import com.immogest.core.entity.Candidature;
import jakarta.ejb.SessionContext;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.security.Principal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ApplicationDraftServiceTest {
    private final EntityManager entityManager = mock(EntityManager.class);
    private final SessionContext context = mock(SessionContext.class);
    private final TypedQuery<Candidat> candidateQuery = mock(TypedQuery.class);
    private final TypedQuery<Long> countQuery = mock(TypedQuery.class);
    private final Candidat candidate = mock(Candidat.class);
    private final Bien bien = mock(Appartement.class);
    private final ApplicationDraftService service = new ApplicationDraftService(entityManager, context);
    private Candidature saved;

    @BeforeEach
    void setup() throws Exception {
        Principal principal = () -> "candidate-keycloak-id";
        when(context.getCallerPrincipal()).thenReturn(principal);
        when(entityManager.createQuery(anyString(), eq(Candidat.class))).thenReturn(candidateQuery);
        when(candidateQuery.setParameter(anyString(), any())).thenReturn(candidateQuery);
        when(candidateQuery.setMaxResults(1)).thenReturn(candidateQuery);
        when(candidateQuery.getResultList()).thenReturn(List.of(candidate));
        when(candidate.getId()).thenReturn(4L);
        when(entityManager.find(Bien.class, 7L)).thenReturn(bien);
        when(bien.getId()).thenReturn(7L);
        when(bien.getStatut()).thenReturn("DISPONIBLE");
        when(bien.getLoyerBase()).thenReturn(new BigDecimal("4000"));
        when(entityManager.createQuery(anyString(), eq(Long.class))).thenReturn(countQuery);
        when(countQuery.setParameter(anyString(), any())).thenReturn(countQuery);
        when(countQuery.getSingleResult()).thenReturn(0L);
        doAnswer(invocation -> {
            saved = invocation.getArgument(0);
            Field id = Candidature.class.getDeclaredField("id");
            id.setAccessible(true);
            id.set(saved, 9L);
            return null;
        }).when(entityManager).persist(any(Candidature.class));
        when(entityManager.find(Candidature.class, 9L)).thenAnswer(invocation -> saved);
    }

    @Test
    void persistsDraftThenBlocksUnaffordableSubmission() {
        assertEquals("BROUILLON", service.start(7L, new BigDecimal("10000")).statut());

        assertEquals("BLOQUEE_SOLVABILITE", service.submit().statut());
        assertEquals("BLOQUEE_SOLVABILITE", saved.getStatut());
        verify(entityManager).lock(candidate, LockModeType.PESSIMISTIC_WRITE);
        verify(entityManager).persist(saved);
    }

    @Test
    void guarantorAllowsSubmission() {
        service.start(7L, new BigDecimal("10000"));
        service.setGuarantor(true, "Guarantor", new BigDecimal("12000"));

        assertEquals("SOUMISE", service.submit().statut());
        assertEquals("Guarantor", saved.getNomGarant());
    }

    @Test
    void unpaidRentPreventsStartingDraft() {
        when(candidate.getBloqueImpayes()).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> service.start(7L, new BigDecimal("10000")));

        verify(entityManager, never()).persist(any(Candidature.class));
    }
}
