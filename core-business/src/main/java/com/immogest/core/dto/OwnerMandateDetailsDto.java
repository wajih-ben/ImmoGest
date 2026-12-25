package com.immogest.core.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Manager-only owner and mandate projection. */
public record OwnerMandateDetailsDto(Long ownerId, Long mandateId,
                                     String nom, String prenom, String email,
                                     String telephone, String iban, String adresse,
                                     String mandatReference, BigDecimal tauxHonoraires,
                                     LocalDate dateDebut, LocalDate dateFin, String statut) {
}
