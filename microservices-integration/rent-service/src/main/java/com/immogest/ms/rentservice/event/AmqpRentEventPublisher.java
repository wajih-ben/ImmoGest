package com.immogest.ms.rentservice.event;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;

/**
 * Publie les evenements metier loyers/paiements/impayes sur immogest.events.topic (F-22, F-23, RM-03).
 */
@Component
public class AmqpRentEventPublisher implements RentEventPublisher {

    public static final String EVENTS_TOPIC = "immogest.events.topic";
    private static final Logger LOG = LoggerFactory.getLogger(AmqpRentEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public AmqpRentEventPublisher(ObjectProvider<RabbitTemplate> rabbitTemplateProvider) {
        this.rabbitTemplate = rabbitTemplateProvider.getIfAvailable();
    }

    @Override
    public void publishAppelLoyerEmis(
        Long appelLoyerId,
        Long bailId,
        Long locataireId,
        Integer mois,
        Integer annee,
        BigDecimal montantTotal
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("appelLoyerId", appelLoyerId);
        payload.put("bailId", bailId);
        payload.put("locataireId", locataireId);
        payload.put("mois", mois);
        payload.put("annee", annee);
        payload.put("montantTotal", montantTotal);
        send("AppelLoyerEmis", String.valueOf(appelLoyerId), payload);
    }

    @Override
    public void publishPaiementRecu(
        Long paiementId,
        Long appelLoyerId,
        Long bailId,
        BigDecimal montant,
        String statutAppel,
        String refQuittancePdf
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("paiementId", paiementId);
        payload.put("appelLoyerId", appelLoyerId);
        payload.put("bailId", bailId);
        payload.put("montant", montant);
        payload.put("statutAppel", statutAppel);
        if (refQuittancePdf != null) {
            payload.put("refQuittancePdf", refQuittancePdf);
        }
        send("PaiementRecu", String.valueOf(paiementId), payload);
    }

    @Override
    public void publishLoyerImpayeDetecte(
        Long dossierImpayeId,
        Long appelLoyerId,
        Long bailId,
        String statutGarantie,
        boolean procedureRecouvrement
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("dossierImpayeId", dossierImpayeId);
        payload.put("appelLoyerId", appelLoyerId);
        payload.put("bailId", bailId);
        payload.put("statutGarantie", statutGarantie);
        payload.put("procedureRecouvrement", procedureRecouvrement);
        send("LoyerImpayeDetecte", String.valueOf(dossierImpayeId), payload);
    }

    @Override
    public void publishReversementEffectue(
        Long reversementId,
        Long proprietaireId,
        Long bienId,
        Integer mois,
        Integer annee,
        BigDecimal montantNet
    ) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("reversementId", reversementId);
        payload.put("proprietaireId", proprietaireId);
        payload.put("bienId", bienId);
        payload.put("mois", mois);
        payload.put("annee", annee);
        payload.put("montantNet", montantNet);
        send("ReversementEffectue", String.valueOf(reversementId), payload);
    }

    private void send(String eventType, String aggregateId, Map<String, Object> payload) {
        Map<String, Object> envelope = Map.of(
            "eventId", UUID.randomUUID().toString(),
            "eventType", eventType,
            "schemaVersion", 1,
            "occurredAt", Instant.now().toString(),
            "correlationId", UUID.randomUUID().toString(),
            "aggregateId", aggregateId,
            "payload", payload
        );

        if (rabbitTemplate == null) {
            LOG.info("Broker AMQP non configure localement - evenement {} simule : {}", eventType, envelope);
            return;
        }
        try {
            rabbitTemplate.convertAndSend(EVENTS_TOPIC, eventType, envelope);
        } catch (Exception ex) {
            LOG.warn("Impossible de publier {} sur {} : {}", eventType, EVENTS_TOPIC, ex.getMessage());
        }
    }
}
