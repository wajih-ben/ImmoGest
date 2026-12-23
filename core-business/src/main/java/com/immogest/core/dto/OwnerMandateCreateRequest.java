package com.immogest.core.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Creates a new owner and their first management mandate together. */
public record OwnerMandateCreateRequest(
        String nom,
        String prenom,
        String email,
        String telephone,
        String iban,
        String adresse,
        String mandatReference,
        BigDecimal tauxHonoraires,
        LocalDate dateDebut,
        LocalDate dateFin
) {
}
