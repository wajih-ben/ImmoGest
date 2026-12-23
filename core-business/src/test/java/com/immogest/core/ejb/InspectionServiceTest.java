package com.immogest.core.ejb;

import com.immogest.core.dto.InspectionCreateRequest;
import com.immogest.core.dto.InspectionLineRequest;
import com.immogest.core.dto.InspectionUpdateRequest;
import com.immogest.core.entity.Bail;
import com.immogest.core.entity.Bien;
import com.immogest.core.entity.EtatDesLieux;
import com.immogest.core.entity.LigneEtatLieux;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.lang.reflect.Field;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class InspectionServiceTest {
    private final EntityManager entityManager = mock(EntityManager.class);
    private final ManagerAccess access = mock(ManagerAccess.class);
    private final TypedQuery<Long> countQuery = mock(TypedQuery.class);
    private final Bail lease = mock(Bail.class);
    private final Bien bien = mock(Bien.class);
    private final InspectionService service = new InspectionService(entityManager, access);
    private final InspectionCreateRequest request = new InspectionCreateRequest(5L, 0, "entree",
            LocalDate.of(2030, 6, 1), "  Clean  ",
            List.of(new InspectionLineRequest("  Kitchen ", " Walls ", " bon ", " White ")));

    @BeforeEach
    void setup() {
        when(entityManager.find(Bail.class, 5L, LockModeType.PESSIMISTIC_WRITE)).thenReturn(lease);
        when(lease.getId()).thenReturn(5L);
        when(lease.getVersion()).thenReturn(0);
        when(lease.getStatut()).thenReturn("ACTIF");
        when(lease.getBien()).thenReturn(bien);
        when(entityManager.createQuery(anyString(), eq(Long.class))).thenReturn(countQuery);
        when(countQuery.setParameter(anyString(), any())).thenReturn(countQuery);
        when(countQuery.getSingleResult()).thenReturn(0L);
    }

    @Test
    void persistsInspectionAndRoomLinesTogether() {
        assertEquals("ENTREE", service.create(request).typeEdl());

        ArgumentCaptor<EtatDesLieux> header = ArgumentCaptor.forClass(EtatDesLieux.class);
        ArgumentCaptor<LigneEtatLieux> line = ArgumentCaptor.forClass(LigneEtatLieux.class);
        verify(entityManager).persist(header.capture());
        verify(entityManager).persist(line.capture());
        assertEquals("Clean", header.getValue().getObservations());
        assertEquals("Kitchen", line.getValue().getPiece());
        assertEquals("BON", line.getValue().getEtat());
        assertEquals(header.getValue(), line.getValue().getEtatDesLieux());
        verify(entityManager).flush();
        verify(entityManager).lock(lease, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
    }

    @Test
    void rejectsSecondInspectionOfSameType() {
        when(countQuery.getSingleResult()).thenReturn(1L);

        assertThrows(IllegalStateException.class, () -> service.create(request));

        verify(entityManager, never()).persist(any(EtatDesLieux.class));
    }

    @Test
    void rejectsUnknownConditionBeforeLocking() {
        InspectionCreateRequest invalid = new InspectionCreateRequest(5L, 0, "ENTREE",
                LocalDate.of(2030, 6, 1), null,
                List.of(new InspectionLineRequest("Kitchen", "Walls", "BROKEN", null)));

        assertThrows(IllegalArgumentException.class, () -> service.create(invalid));

        verify(entityManager, never()).find(Bail.class, 5L, LockModeType.PESSIMISTIC_WRITE);
    }

    @Test
    void refusesEntryInspectionForUnsignedLease() {
        when(lease.getStatut()).thenReturn("EN_ATTENTE_SIGNATURE");

        assertThrows(IllegalStateException.class, () -> service.create(request));

        verify(entityManager, never()).persist(any(EtatDesLieux.class));
    }

    @Test
    void readsInspectionWithLinesAfterPortfolioCheck() throws Exception {
        EtatDesLieux inspection = new EtatDesLieux();
        Field id = EtatDesLieux.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(inspection, 12L);
        inspection.setBail(lease);
        inspection.setTypeEdl("ENTREE");
        inspection.setDateEdl(LocalDate.of(2030, 6, 1));
        LigneEtatLieux line = new LigneEtatLieux();
        line.setPiece("Kitchen");
        line.setElement("Walls");
        line.setEtat("BON");
        TypedQuery<LigneEtatLieux> linesQuery = mock(TypedQuery.class);
        when(entityManager.find(EtatDesLieux.class, 12L)).thenReturn(inspection);
        when(entityManager.createQuery(anyString(), eq(LigneEtatLieux.class))).thenReturn(linesQuery);
        when(linesQuery.setParameter(anyString(), any())).thenReturn(linesQuery);
        when(linesQuery.getResultList()).thenReturn(List.of(line));

        assertEquals("Kitchen", service.find(12L).lignes().get(0).piece());

        verify(access).requireDirectPortfolio(bien);
    }

    @Test
    void deniesInspectionOutsidePortfolioBeforeReadingLines() {
        EtatDesLieux inspection = new EtatDesLieux();
        inspection.setBail(lease);
        when(entityManager.find(EtatDesLieux.class, 12L)).thenReturn(inspection);
        doThrow(new SecurityException("Outside portfolio")).when(access).requireDirectPortfolio(bien);

        assertThrows(SecurityException.class, () -> service.find(12L));

        verify(entityManager, never()).createQuery(anyString(), eq(LigneEtatLieux.class));
    }

    @Test
    void listsOnlyInspectionsForAuthorizedLease() {
        EtatDesLieux inspection = new EtatDesLieux();
        inspection.setBail(lease);
        inspection.setTypeEdl("SORTIE");
        inspection.setDateEdl(LocalDate.of(2031, 5, 31));
        TypedQuery<EtatDesLieux> inspectionsQuery = mock(TypedQuery.class);
        TypedQuery<LigneEtatLieux> linesQuery = mock(TypedQuery.class);
        when(entityManager.find(Bail.class, 5L)).thenReturn(lease);
        when(entityManager.createQuery(anyString(), eq(EtatDesLieux.class))).thenReturn(inspectionsQuery);
        when(inspectionsQuery.setParameter(anyString(), any())).thenReturn(inspectionsQuery);
        when(inspectionsQuery.getResultList()).thenReturn(List.of(inspection));
        when(entityManager.createQuery(anyString(), eq(LigneEtatLieux.class))).thenReturn(linesQuery);
        when(linesQuery.setParameter(anyString(), any())).thenReturn(linesQuery);
        when(linesQuery.getResultList()).thenReturn(List.of());

        assertEquals("SORTIE", service.listForLease(5L).get(0).typeEdl());

        verify(access).requireDirectPortfolio(bien);
    }

    @Test
    void updateReplacesLinesAndChangesLeaseVersion() throws Exception {
        EtatDesLieux inspection = inspectionForUpdate();
        LigneEtatLieux oldLine = new LigneEtatLieux();
        TypedQuery<LigneEtatLieux> linesQuery = mock(TypedQuery.class);
        when(countQuery.getResultList()).thenReturn(List.of(5L));
        when(entityManager.find(EtatDesLieux.class, 12L)).thenReturn(inspection);
        when(entityManager.createQuery(anyString(), eq(LigneEtatLieux.class))).thenReturn(linesQuery);
        when(linesQuery.setParameter(anyString(), any())).thenReturn(linesQuery);
        when(linesQuery.getResultList()).thenReturn(List.of(oldLine));
        InspectionUpdateRequest update = new InspectionUpdateRequest(12L, 0,
                LocalDate.of(2030, 6, 2), "  Updated  ",
                List.of(new InspectionLineRequest("Bedroom", "Floor", "USAGE", null)));

        assertEquals("Bedroom", service.update(update).lignes().get(0).piece());

        verify(entityManager).remove(oldLine);
        verify(entityManager).persist(any(LigneEtatLieux.class));
        verify(entityManager).lock(lease, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        assertEquals("Updated", inspection.getObservations());
    }

    @Test
    void updateRejectsStaleLeaseVersionBeforeReplacingLines() {
        when(countQuery.getResultList()).thenReturn(List.of(5L));
        when(lease.getVersion()).thenReturn(1);
        InspectionUpdateRequest update = new InspectionUpdateRequest(12L, 0,
                LocalDate.of(2030, 6, 2), null,
                List.of(new InspectionLineRequest("Bedroom", "Floor", "BON", null)));

        assertThrows(OptimisticLockException.class, () -> service.update(update));

        verify(entityManager, never()).remove(any());
    }

    @Test
    void updateRejectsInspectionWithGeneratedPdf() throws Exception {
        EtatDesLieux inspection = inspectionForUpdate();
        inspection.setCheminPdf("private/inspection.pdf");
        when(countQuery.getResultList()).thenReturn(List.of(5L));
        when(entityManager.find(EtatDesLieux.class, 12L)).thenReturn(inspection);
        InspectionUpdateRequest update = new InspectionUpdateRequest(12L, 0,
                LocalDate.of(2030, 6, 2), null,
                List.of(new InspectionLineRequest("Bedroom", "Floor", "BON", null)));

        assertThrows(IllegalStateException.class, () -> service.update(update));

        verify(entityManager, never()).remove(any());
    }

    private EtatDesLieux inspectionForUpdate() throws Exception {
        EtatDesLieux inspection = new EtatDesLieux();
        Field id = EtatDesLieux.class.getDeclaredField("id");
        id.setAccessible(true);
        id.set(inspection, 12L);
        inspection.setBail(lease);
        inspection.setTypeEdl("ENTREE");
        inspection.setDateEdl(LocalDate.of(2030, 6, 1));
        return inspection;
    }
}
