package com.immogest.ms.maintenanceservice.dto;

import com.immogest.ms.maintenanceservice.entity.AlerteDiagnostic;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record DiagnosticDto(
    Long id,
    Long bienId,
    String typeDiagnostic,
    LocalDate dateExpiration,
    Boolean bloquantLocation,
    Boolean alerteEnvoyee,
    Boolean expire,
    LocalDateTime updatedAt
) {
    public static DiagnosticDto from(AlerteDiagnostic entity) {
        boolean isExpired = entity.getDateExpiration().isBefore(LocalDate.now());
        return new DiagnosticDto(
            entity.getId(),
            entity.getBienId(),
            entity.getTypeDiagnostic(),
            entity.getDateExpiration(),
            entity.getBloquantLocation(),
            entity.getAlerteEnvoyee(),
            isExpired,
            entity.getUpdatedAt()
        );
    }
}
