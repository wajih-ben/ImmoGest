package com.immogest.ms.notificationservice.service;

import com.immogest.ms.notificationservice.channel.EmailSender;
import com.immogest.ms.notificationservice.channel.WebRelayClient;
import com.immogest.ms.notificationservice.document.NotificationDocument;
import com.immogest.ms.notificationservice.dto.NotificationDto;
import com.immogest.ms.notificationservice.dto.NotificationRequest;
import com.immogest.ms.notificationservice.exception.BusinessException;
import com.immogest.ms.notificationservice.exception.ResourceNotFoundException;
import com.immogest.ms.notificationservice.repository.NotificationRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationService.class);
    private static final Set<String> CANAUX_VALIDES = Set.of("EMAIL", "SMS", "WEBSOCKET");

    private final NotificationRepository notificationRepository;
    private final EmailSender emailSender;
    private final WebRelayClient webRelayClient;

    public NotificationService(
        NotificationRepository notificationRepository,
        EmailSender emailSender
    ) {
        this(notificationRepository, emailSender, (WebRelayClient) null);
    }

    @Autowired
    public NotificationService(
        NotificationRepository notificationRepository,
        EmailSender emailSender,
        ObjectProvider<WebRelayClient> webRelayClientProvider
    ) {
        this(notificationRepository, emailSender,
            webRelayClientProvider != null ? webRelayClientProvider.getIfAvailable() : null);
    }

    public NotificationService(
        NotificationRepository notificationRepository,
        EmailSender emailSender,
        WebRelayClient webRelayClient
    ) {
        this.notificationRepository = notificationRepository;
        this.emailSender = emailSender;
        this.webRelayClient = webRelayClient;
    }

    /**
     * Envoie une notification sur le canal demande (EMAIL/SMS/WEBSOCKET) et la persiste dans MongoDB.
     */
    public NotificationDto envoyerNotification(NotificationRequest request) {
        String canal = request.canal().trim().toUpperCase();
        if (!CANAUX_VALIDES.contains(canal)) {
            throw new BusinessException("Canal de notification invalide : " + request.canal());
        }

        String statutEnvoi;
        if ("EMAIL".equals(canal)) {
            boolean ok = emailSender.sendEmail(request.destinataireEmail(), request.titre(), request.contenu());
            statutEnvoi = ok ? "ENVOYE" : "ECHEC";
        } else if ("SMS".equals(canal)) {
            LOG.info("[SMS SIMULE] destinataire={} titre={}", request.destinataireId(), request.titre());
            statutEnvoi = "ENVOYE";
        } else {
            LOG.info("[WEBSOCKET] destinataire={} titre={}", request.destinataireId(), request.titre());
            if (webRelayClient != null) {
                webRelayClient.push(
                    String.valueOf(request.destinataireId()),
                    request.titre(),
                    request.contenu(),
                    request.typeEvenement()
                );
            }
            statutEnvoi = "ENVOYE";
        }

        NotificationDocument doc = new NotificationDocument();
        doc.setDestinataireId(request.destinataireId());
        doc.setRole(request.role() != null ? request.role().trim().toUpperCase() : "LOCATAIRE");
        doc.setCanal(canal);
        doc.setTypeEvenement(request.typeEvenement().trim());
        doc.setTitre(request.titre().trim());
        doc.setContenu(request.contenu());
        doc.setLu(false);
        doc.setStatutEnvoi(statutEnvoi);
        doc.setDateCreation(Instant.now());

        return NotificationDto.fromDocument(notificationRepository.save(doc));
    }

    public List<NotificationDto> listNotifications(Long destinataireId, boolean nonLuesSeulement) {
        List<NotificationDocument> docs = nonLuesSeulement
            ? notificationRepository.findByDestinataireIdAndLuFalseOrderByDateCreationDesc(destinataireId)
            : notificationRepository.findByDestinataireIdOrderByDateCreationDesc(destinataireId);
        return docs.stream().map(NotificationDto::fromDocument).toList();
    }

    public NotificationDto marquerCommeLue(String id) {
        NotificationDocument doc = notificationRepository.findById(id)
            .orElseThrow(() -> new ResourceNotFoundException("Notification introuvable : " + id));
        doc.setLu(true);
        return NotificationDto.fromDocument(notificationRepository.save(doc));
    }
}
