package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.immogest.ms.incidentservice.dto.IncidentDeclareRequest;
import com.immogest.ms.incidentservice.dto.IncidentDto;
import com.immogest.ms.incidentservice.dto.QualificationIncidentRequest;
import com.immogest.ms.incidentservice.entity.Incident;
import com.immogest.ms.incidentservice.event.IncidentEventPublisher;
import com.immogest.ms.incidentservice.repository.HistoriqueIncidentRepository;
import com.immogest.ms.incidentservice.repository.IncidentRepository;
import com.immogest.ms.incidentservice.service.IncidentService;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith({MockitoExtension.class, FeatureReportExtension.class})
@DisplayName("RM-05 : Notification immediate (< 1 min) des incidents graves")
class RM05Test {

    @Mock
    private IncidentRepository incidentRepository;

    @Mock
    private HistoriqueIncidentRepository historiqueRepository;

    @Mock
    private IncidentEventPublisher eventPublisher;

    @InjectMocks
    private IncidentService service;

    @Test
    @DisplayName("RM-05 : Declaration incident grave (DEGAT_EAUX) -> Publie IncidentGraveDeclare et alerteGraveEnvoyee=true")
    void incidentGraveDeclare_shouldPublishImmediateAlert() {
        when(incidentRepository.save(any(Incident.class))).thenAnswer(inv -> {
            Incident i = inv.getArgument(0);
            if (i.getId() == null) {
                i.setId(100L);
            }
            return i;
        });

        IncidentDto dto = service.declarer(
            new IncidentDeclareRequest(10L, 42L, 88L, "DEGAT_EAUX", null, "Inondation salon"),
            "locataire-88"
        );

        assertEquals("GRAVE", dto.gravite());
        assertTrue(dto.alerteGraveEnvoyee());
        verify(eventPublisher, times(1)).publishIncidentGrave(eq(100L), eq(10L), isNull(), eq("DEGAT_EAUX"), any());
    }

    @Test
    @DisplayName("RM-05 : Incident passe en GRAVE lors de la qualification -> Declenche l'alerte urgente sans doublon")
    void qualificationAsGrave_shouldTriggerAlertOnce() {
        Incident inc = new Incident();
        inc.setId(101L);
        inc.setReference("INC-101");
        inc.setBienId(10L);
        inc.setBailId(42L);
        inc.setLocataireId(88L);
        inc.setCategorie("AUTRE");
        inc.setGravite("NORMALE");
        inc.setStatut("DECLARE");
        inc.setAlerteGraveEnvoyee(false);
        inc.setDescription("Mur fissure");

        when(incidentRepository.findById(101L)).thenReturn(Optional.of(inc));
        when(incidentRepository.save(any(Incident.class))).thenAnswer(inv -> inv.getArgument(0));

        IncidentDto dto = service.qualifier(101L, new QualificationIncidentRequest("GRAVE", "Urgent"), "gest-1");

        assertEquals("GRAVE", dto.gravite());
        assertTrue(dto.alerteGraveEnvoyee());
        verify(eventPublisher, times(1)).publishIncidentGrave(eq(101L), eq(10L), isNull(), eq("AUTRE"), any());
    }

    @Test
    @DisplayName("RM-05 : Incident NORMALE -> Aucune alerte d'urgence publiee")
    void incidentNormal_shouldNotTriggerGraveAlert() {
        when(incidentRepository.save(any(Incident.class))).thenAnswer(inv -> {
            Incident i = inv.getArgument(0);
            i.setId(102L);
            return i;
        });

        IncidentDto dto = service.declarer(
            new IncidentDeclareRequest(10L, 42L, 88L, "MENUISERIE", "NORMALE", "Volet coince"),
            "locataire-88"
        );

        assertEquals("NORMALE", dto.gravite());
        assertFalse(dto.alerteGraveEnvoyee());
        verify(eventPublisher, never()).publishIncidentGrave(any(), any(), any(), any(), any());
    }
}
