package com.immogest.core.dto;

import java.time.LocalDateTime;

public record VisitDto(Long id, Long bienId, Long agentId, Long candidatId,
                       LocalDateTime dateDebut, LocalDateTime dateFin, String statut) {
}
