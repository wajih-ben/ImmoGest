package com.immogest.core.dto;

import java.time.LocalDateTime;

public record VisitCreateRequest(Long bienId, Long candidatId,
                                 LocalDateTime dateDebut, LocalDateTime dateFin) {
}
