package com.immogest.ms.tests;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

import com.immogest.ms.garantiesoapservice.endpoint.GarantieEndpoint;
import com.immogest.ms.rentservice.entity.AppelLoyer;
import com.immogest.ms.rentservice.entity.DossierImpaye;
import com.immogest.ms.rentservice.event.RentEventPublisher;
import com.immogest.ms.rentservice.repository.AppelLoyerRepository;
import com.immogest.ms.rentservice.repository.DossierImpayeRepository;
import com.immogest.ms.rentservice.repository.PaiementRepository;
import com.immogest.ms.rentservice.service.GarantieRetryScheduler;
import com.immogest.ms.rentservice.service.ImpayeService;
import com.immogest.ms.rentservice.soap.GarantieDecision;
import com.immogest.ms.rentservice.soap.GarantieSoapClient;
import com.immogest.ms.rentservice.soap.SpringWsGarantieSoapClient;
import java.io.StringReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

@ExtendWith({FeatureReportExtension.class, MockitoExtension.class})
@DisplayName("RM-03 : Garantie loyers SOAP & Resilience4j fallback")
class RM03Test {

    @Mock
    private AppelLoyerRepository appelLoyerRepository;

    @Mock
    private PaiementRepository paiementRepository;

    @Mock
    private DossierImpayeRepository dossierImpayeRepository;

    @Mock
    private GarantieSoapClient garantieSoapClient;

    @Mock
    private RentEventPublisher eventPublisher;

    @InjectMocks
    private ImpayeService impayeService;

    @Test
    @DisplayName("RM-03 : Simulateur SOAP accepte le sinistre -> Retourne COUVERT et reduit le plafond annuel")
    void soapEndpoint_couvert() throws Exception {
        GarantieEndpoint endpoint = new GarantieEndpoint();
        String xml = """
            <DeclareImpayeRequest xmlns="http://immogest.com/garantie/soap">
                <bailId>50</bailId>
                <appelLoyerId>10</appelLoyerId>
                <montantDu>4500.00</montantDu>
            </DeclareImpayeRequest>
            """;
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));

        Element response = endpoint.declareImpaye(doc.getDocumentElement());

        String statut = response.getElementsByTagNameNS(GarantieEndpoint.NAMESPACE_URI, "statutGarantie").item(0).getTextContent();
        String restant = response.getElementsByTagNameNS(GarantieEndpoint.NAMESPACE_URI, "plafondAnnuelRestant").item(0).getTextContent();
        assertEquals("COUVERT", statut);
        assertEquals("55500.00", restant);
    }

    @Test
    @DisplayName("RM-03 : Simulateur SOAP refuse si montant depasse plafond annuel -> Retourne REFUSE")
    void soapEndpoint_refuseSiPlafondDepasse() throws Exception {
        GarantieEndpoint endpoint = new GarantieEndpoint();
        String xml = """
            <DeclareImpayeRequest xmlns="http://immogest.com/garantie/soap">
                <bailId>51</bailId>
                <appelLoyerId>11</appelLoyerId>
                <montantDu>75000.00</montantDu>
            </DeclareImpayeRequest>
            """;
        DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
        factory.setNamespaceAware(true);
        Document doc = factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));

        Element response = endpoint.declareImpaye(doc.getDocumentElement());

        String statut = response.getElementsByTagNameNS(GarantieEndpoint.NAMESPACE_URI, "statutGarantie").item(0).getTextContent();
        assertEquals("REFUSE", statut);
    }

    @Test
    @DisplayName("RM-03 : Client SOAP Resilience4j quand service indisponible -> Fallback EN_ATTENTE_GARANTIE sans exception")
    void resilience4jFallback_enAttenteGarantie() {
        SpringWsGarantieSoapClient failingClient = new SpringWsGarantieSoapClient("http://127.0.0.1:19999/ws") {
            @Override
            protected GarantieDecision invokeSoap(Long bailId, Long appelLoyerId, BigDecimal montantDu) {
                throw new RuntimeException("Connection refused");
            }
        };

        GarantieDecision decision = failingClient.declareImpaye(50L, 10L, new BigDecimal("4500.00"));

        assertFalse(decision.soapDisponible());
        assertEquals("EN_ATTENTE_GARANTIE", decision.statutGarantie());
        assertEquals(BigDecimal.ZERO, decision.montantCouvert());
    }

    @Test
    @DisplayName("RM-03 : Detection impaye avec SOAP COUVERT -> Enregistre montantCouvert et nbTentativesSoap=1")
    void impayeService_declaresSoapCouvert() {
        AppelLoyer appel = new AppelLoyer();
        appel.setId(300L);
        appel.setBailId(55L);
        appel.setMontantTotal(new BigDecimal("4000.00"));
        appel.setDateEcheance(LocalDate.of(2026, 2, 5));
        appel.setStatut("EMIS");

        when(appelLoyerRepository.findByStatutInAndDateEcheanceBefore(any(), any())).thenReturn(List.of(appel));
        when(dossierImpayeRepository.findByAppelLoyerId(300L)).thenReturn(Optional.empty());
        when(dossierImpayeRepository.countByBailId(55L)).thenReturn(0L);
        when(paiementRepository.sumMontantByAppelLoyerId(300L)).thenReturn(BigDecimal.ZERO);
        when(garantieSoapClient.declareImpaye(55L, 300L, new BigDecimal("4000.00")))
            .thenReturn(new GarantieDecision("COUVERT", new BigDecimal("4000.00"), new BigDecimal("56000.00"), true, "OK"));
        when(dossierImpayeRepository.save(any(DossierImpaye.class))).thenAnswer(inv -> {
            DossierImpaye d = inv.getArgument(0);
            d.setId(99L);
            return d;
        });

        var result = impayeService.detecterImpayes(LocalDate.of(2026, 3, 1));

        assertEquals(1, result.size());
        assertEquals("COUVERT", result.get(0).statutGarantie());
        assertEquals(new BigDecimal("4000.00"), result.get(0).montantCouvert());
        assertEquals(1, result.get(0).nbTentativesSoap());
    }

    @Test
    @DisplayName("RM-03 : Ordonnanceur @Scheduled relance uniquement les dossiers EN_ATTENTE_GARANTIE eligibles")
    void scheduler_retriesPendingDossiers() {
        DossierImpaye pending = new DossierImpaye();
        pending.setId(101L);
        pending.setStatutGarantie("EN_ATTENTE_GARANTIE");
        pending.setNbTentativesSoap(2);
        pending.setProcedureRecouvrement(false);

        DossierImpaye maxAttemptsReached = new DossierImpaye();
        maxAttemptsReached.setId(102L);
        maxAttemptsReached.setStatutGarantie("EN_ATTENTE_GARANTIE");
        maxAttemptsReached.setNbTentativesSoap(10);
        maxAttemptsReached.setProcedureRecouvrement(false);

        when(dossierImpayeRepository.findByStatutGarantie("EN_ATTENTE_GARANTIE"))
            .thenReturn(List.of(pending, maxAttemptsReached));

        ImpayeService mockImpayeService = mock(ImpayeService.class);
        GarantieRetryScheduler scheduler = new GarantieRetryScheduler(dossierImpayeRepository, mockImpayeService, 10);

        int retried = scheduler.relancerDossiersEnAttente();

        assertEquals(1, retried);
        verify(mockImpayeService).declarerGarantieSoap(101L);
        verify(mockImpayeService, never()).declarerGarantieSoap(102L);
    }
}
