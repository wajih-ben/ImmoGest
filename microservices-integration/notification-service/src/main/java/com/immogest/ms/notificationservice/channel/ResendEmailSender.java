package com.immogest.ms.notificationservice.channel;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Client HTTP vers Resend (https://api.resend.com/emails) pour l'envoi reel d'e-mails (F-25).
 */
@Component
public class ResendEmailSender implements EmailSender {

    private static final Logger LOG = LoggerFactory.getLogger(ResendEmailSender.class);

    private final WebClient webClient;
    private final String apiKey;
    private final String fromEmail;

    public ResendEmailSender(
        @Value("${immogest.resend.api-key:}") String apiKey,
        @Value("${immogest.resend.from-email:onboarding@resend.dev}") String fromEmail
    ) {
        this.webClient = WebClient.builder().baseUrl("https://api.resend.com").build();
        this.apiKey = apiKey;
        this.fromEmail = fromEmail;
    }

    @Override
    public boolean sendEmail(String toEmail, String subject, String content) {
        if (toEmail == null || toEmail.isBlank() || apiKey == null || apiKey.isBlank()) {
            LOG.warn("Envoi email Resend ignore : adresse ou cle API manquante");
            return false;
        }
        try {
            webClient.post()
                .uri("/emails")
                .header("Authorization", "Bearer " + apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(Map.of(
                    "from", fromEmail,
                    "to", new String[]{toEmail},
                    "subject", subject,
                    "text", content
                ))
                .retrieve()
                .toBodilessEntity()
                .block();
            return true;
        } catch (Exception ex) {
            LOG.warn("Echec envoi email Resend vers {} : {}", toEmail, ex.getMessage());
            return false;
        }
    }
}
