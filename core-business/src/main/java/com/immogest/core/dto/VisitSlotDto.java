package com.immogest.core.dto;

import java.time.LocalDateTime;

public record VisitSlotDto(Long visitId, Long agentId, LocalDateTime dateDebut,
                           LocalDateTime dateFin, String statut) {
}
