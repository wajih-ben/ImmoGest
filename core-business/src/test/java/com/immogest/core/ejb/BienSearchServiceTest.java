package com.immogest.core.ejb;

import com.immogest.core.dto.BienSearchRequest;
import com.immogest.core.dto.BienSearchResultDto;
import com.immogest.core.entity.Adresse;
import com.immogest.core.entity.Appartement;
import com.immogest.core.entity.TypeBien;
import com.immogest.core.repository.BienPage;
import com.immogest.core.repository.BienRepository;
import com.immogest.core.repository.BienSearchFilter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BienSearchServiceTest {
    @Test
    void returnsOnlyListingFieldsAndForcesAvailableStatus() {
        BienRepository repository = mock(BienRepository.class);
        Appartement bien = new Appartement();
        bien.setReference("APT-001");
        bien.setSurface(new BigDecimal("72.50"));
        bien.setNbPieces(3);
        bien.setLoyerBase(new BigDecimal("4500.00"));
        bien.setCharges(new BigDecimal("250.00"));
        Adresse adresse = new Adresse();
        adresse.setVille("Meknes");
        adresse.setQuartier("Hamria");
        bien.setAdresse(adresse);
        TypeBien type = new TypeBien();
        type.setCode("APPARTEMENT");
        bien.setTypeBien(type);

        when(repository.search(any())).thenReturn(new BienPage(List.of(bien), 1, 0, 20));
        BienSearchRequest request = new BienSearchRequest(
                "Meknes", null, null, null, null, null, null, 0, 20);
        BienSearchResultDto result = new BienSearchService(repository).searchAvailable(request);

        ArgumentCaptor<BienSearchFilter> filter = ArgumentCaptor.forClass(BienSearchFilter.class);
        verify(repository).search(filter.capture());
        assertEquals("DISPONIBLE", filter.getValue().statut());
        assertEquals("Meknes", filter.getValue().ville());
        assertEquals(1, result.total());
        assertEquals("Hamria", result.items().get(0).quartier());
        assertEquals("APPARTEMENT", result.items().get(0).typeCode());
    }

    @Test
    void rejectsInvalidPageBeforeQuerying() {
        BienRepository repository = mock(BienRepository.class);
        BienSearchRequest request = new BienSearchRequest(
                null, null, null, null, null, null, null, -1, 20);

        assertThrows(IllegalArgumentException.class,
                () -> new BienSearchService(repository).searchAvailable(request));
        verify(repository, never()).search(any());
    }

    @Test
    void publicDetailOnlyReturnsAvailableProperties() {
        BienRepository repository = mock(BienRepository.class);
        Appartement bien = new Appartement();
        bien.setReference("APT-2");
        bien.setStatut("LOUE");
        when(repository.findById(2)).thenReturn(Optional.of(bien));

        BienSearchService service = new BienSearchService(repository);
        assertEquals(Optional.empty(), service.findAvailable(2));
        bien.setStatut("DISPONIBLE");
        Adresse adresse = new Adresse();
        adresse.setVille("Meknes");
        bien.setAdresse(adresse);
        assertEquals("APT-2", service.findAvailable(2).orElseThrow().reference());
    }

    @Test
    void managementActionIsLimitedToAccessibleManagerPortfolio() {
        BienRepository repository = mock(BienRepository.class);
        ManagerAccess access = mock(ManagerAccess.class);
        Appartement bien = new Appartement();
        com.immogest.core.entity.Utilisateur manager = mock(com.immogest.core.entity.Utilisateur.class);
        when(manager.getId()).thenReturn(12L);
        bien.setGestionnaire(manager);
        when(repository.findById(2)).thenReturn(Optional.of(bien));
        when(access.accessibleManagerIds()).thenReturn(List.of(13L));
        BienSearchService service = new BienSearchService(repository, access);
        assertEquals(false, service.canManage(2));
        when(access.accessibleManagerIds()).thenReturn(List.of(12L, 13L));
        assertEquals(true, service.canManage(2));
    }
}
