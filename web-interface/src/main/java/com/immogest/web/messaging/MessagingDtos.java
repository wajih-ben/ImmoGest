package com.immogest.web.messaging;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Pure record DTOs for F-28 residence feed and F-29 lease chat.
 * No JPA entities are ever exposed to Servlets, JSPs, or WebSockets.
 */
public final class MessagingDtos {

    private MessagingDtos() {
    }

    public record ResidenceSummaryDto(long id, String nom, String ville, String quartier) {
    }

    public record ResidenceMessageDto(
            long id,
            long residenceId,
            long auteurId,
            String auteurNom,
            String titre,
            String contenu,
            LocalDateTime dateEnvoi,
            long nombreAccuses,
            boolean luParMoi
    ) {
    }

    public record LeaseChatSummaryDto(long bailId, String reference, String bienReference, String statut) {
    }

    public record ChatMessageDto(
            long id,
            long bailId,
            long expediteurId,
            String expediteurNom,
            String contenu,
            boolean lu,
            LocalDateTime dateEnvoi
    ) {
    }

    public record ChatPageDto(List<ChatMessageDto> items, long total, int page, int pageSize) {
    }
}
