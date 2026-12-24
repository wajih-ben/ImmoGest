package com.immogest.ms.maintenanceservice.dto;

import com.immogest.ms.maintenanceservice.entity.Devis;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public record DevisDto(
    Long id,
    Long ordreInterventionId,
    Long prestataireId,
    String prestataireNom,
    BigDecimal montant,
    Boolean estConcurrent,
    Boolean valideProprietaire,
    String statut,
    LocalDateTime dateDevis
) {
    public static DevisDto from(Devis entity) {
        return new DevisDto(
            entity.getId(),
            entity.getOrdreIntervention().getId(),
            entity.getPrestataire().getId(),
            entity.getPrestataire().getNom(),
            entity.getMontant(),
            entity.getEstConcurrent(),
            entity.getValideProprietaire(),
            entity.getStatut(),
            entity.getDateDevis()
        );
    }
}
