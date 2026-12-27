package com.immogest.ms.notificationservice.channel;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Client HTTP vers POST /admin/notifications/relay de web-interface (E3 -> E2 WebSocket).
 */
@Component
public class HttpWebRelayClient implements WebRelayClient {

    private static final Logger LOG = LoggerFactory.getLogger(HttpWebRelayClient.class);

    private final WebClient webClient;
    private final String relayUrl;
    private final String relayKey;

    public HttpWebRelayClient(
        @Value("${immogest.web-relay.url:}") String relayUrl,
        @Value("${immogest.web-relay.key:}") String relayKey
    ) {
        this.relayUrl = relayUrl != null ? relayUrl.trim() : "";
        this.relayKey = relayKey != null ? relayKey.trim() : "";
        this.webClient = WebClient.builder().build();
    }

    @Override
    public boolean push(String subject, String titre, String contenu, String typeEvenement) {
        if (relayUrl.isBlank() || relayKey.isBlank() || subject == null || subject.isBlank()
                || contenu == null || contenu.isBlank()) {
            return false;
        }
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("subject", subject);
        form.add("titre", titre != null ? titre : "Notification");
        form.add("contenu", contenu);
        form.add("typeEvenement", typeEvenement != null ? typeEvenement : "E3_EVENT");

        try {
            webClient.post()
                .uri(relayUrl)
                .header("X-ImmoGest-Relay-Key", relayKey)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(BodyInserters.fromFormData(form))
                .retrieve()
                .toBodilessEntity()
                .block();
            return true;
        } catch (Exception ex) {
            LOG.warn("Echec relais WebSocket E2 ({}) pour subject={} : {}", relayUrl, subject, ex.getMessage());
            return false;
        }
    }
}
