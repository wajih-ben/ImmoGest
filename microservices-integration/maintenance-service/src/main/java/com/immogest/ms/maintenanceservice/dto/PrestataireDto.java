package com.immogest.ms.maintenanceservice.dto;

import com.immogest.ms.maintenanceservice.entity.Prestataire;
import java.time.LocalDateTime;

public record PrestataireDto(
    Long id,
    String nom,
    String specialite,
    String email,
    String telephone,
    Boolean actif,
    LocalDateTime createdAt
) {
    public static PrestataireDto from(Prestataire entity) {
        return new PrestataireDto(
            entity.getId(),
            entity.getNom(),
            entity.getSpecialite(),
            entity.getEmail(),
            entity.getTelephone(),
            entity.getActif(),
            entity.getCreatedAt()
        );
    }
}
