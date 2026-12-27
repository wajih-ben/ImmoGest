package com.immogest.ms.rentservice.service;

import com.immogest.ms.rentservice.entity.DossierImpaye;
import com.immogest.ms.rentservice.repository.DossierImpayeRepository;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * RM-03 : Ordonnanceur de reprise automatique des dossiers EN_ATTENTE_GARANTIE
 * aupres du service SOAP Garantie Loyers.
 */
@Component
public class GarantieRetryScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(GarantieRetryScheduler.class);

    private final DossierImpayeRepository dossierImpayeRepository;
    private final ImpayeService impayeService;
    private final int maxAttempts;

    public GarantieRetryScheduler(
        DossierImpayeRepository dossierImpayeRepository,
        ImpayeService impayeService
    ) {
        this(dossierImpayeRepository, impayeService, 10);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public GarantieRetryScheduler(
        DossierImpayeRepository dossierImpayeRepository,
        ImpayeService impayeService,
        @Value("${immogest.garantie.max-attempts:10}") int maxAttempts
    ) {
        this.dossierImpayeRepository = dossierImpayeRepository;
        this.impayeService = impayeService;
        this.maxAttempts = maxAttempts > 0 ? maxAttempts : 10;
    }

    @Scheduled(fixedDelayString = "${immogest.garantie.retry-delay-ms:300000}")
    public int relancerDossiersEnAttente() {
        List<DossierImpaye> enAttente = dossierImpayeRepository.findByStatutGarantie("EN_ATTENTE_GARANTIE");
        int processed = 0;
        for (DossierImpaye dossier : enAttente) {
            if (dossier.isProcedureRecouvrement()) {
                continue;
            }
            int attempts = dossier.getNbTentativesSoap() != null ? dossier.getNbTentativesSoap() : 0;
            if (attempts >= maxAttempts) {
                continue;
            }
            try {
                impayeService.declarerGarantieSoap(dossier.getId());
                processed++;
            } catch (Exception ex) {
                LOG.warn("Echec relance SOAP pour dossierImpaye={} : {}", dossier.getId(), ex.getMessage());
            }
        }
        return processed;
    }
}
