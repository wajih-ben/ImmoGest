package com.immogest.core.dto;

import java.time.LocalDateTime;

public record AssignmentDto(Long bienId, Long candidatureId, Long candidatId,
                            LocalDateTime dateLimiteSignature, int waitingCount) {
}
