package com.immogest.ms.maintenanceservice.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.immogest.ms.maintenanceservice.dto.PrestataireDto;
import com.immogest.ms.maintenanceservice.dto.PrestataireRequest;
import com.immogest.ms.maintenanceservice.entity.Prestataire;
import com.immogest.ms.maintenanceservice.exception.ResourceNotFoundException;
import com.immogest.ms.maintenanceservice.repository.PrestataireRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PrestataireServiceTest {

    @Mock
    private PrestataireRepository repository;

    @InjectMocks
    private PrestataireService service;

    @Test
    void create_shouldSaveActivePrestataire() {
        when(repository.save(any(Prestataire.class))).thenAnswer(inv -> {
            Prestataire p = inv.getArgument(0);
            p.setId(1L);
            return p;
        });

        PrestataireDto dto = service.create(new PrestataireRequest(
            "  Plomberie Atlas  ", "PLOMBERIE", "contact@atlas.ma", "0612345678"
        ));

        assertEquals(1L, dto.id());
        assertEquals("Plomberie Atlas", dto.nom());
        assertTrue(dto.actif());
    }

    @Test
    void desactiver_shouldArchiveLogicallyWithoutDeleting() {
        Prestataire existing = new Prestataire();
        existing.setId(5L);
        existing.setNom("Elec Pro");
        existing.setSpecialite("ELECTRICITE");
        existing.setEmail("elec@pro.ma");
        existing.setActif(true);

        when(repository.findById(5L)).thenReturn(Optional.of(existing));
        when(repository.save(any(Prestataire.class))).thenAnswer(inv -> inv.getArgument(0));

        PrestataireDto dto = service.desactiver(5L);

        assertFalse(dto.actif());
        verify(repository, never()).delete(any());
    }

    @Test
    void getById_shouldThrowWhenMissing() {
        when(repository.findById(99L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> service.getById(99L));
    }

    @Test
    void list_shouldFilterBySpecialiteWhenProvided() {
        Prestataire p = new Prestataire();
        p.setId(2L);
        p.setNom("Gaz Maroc");
        p.setSpecialite("GAZ");
        p.setEmail("gaz@maroc.ma");
        p.setActif(true);

        when(repository.findBySpecialiteIgnoreCaseAndActifTrueOrderByNomAsc("GAZ")).thenReturn(List.of(p));

        List<PrestataireDto> result = service.list(true, "GAZ");
        assertEquals(1, result.size());
        assertEquals("Gaz Maroc", result.get(0).nom());
    }
}
