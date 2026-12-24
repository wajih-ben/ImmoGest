package com.immogest.ms.maintenanceservice.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record DevisRequest(
    @NotNull(message = "Le prestataire est obligatoire")
    Long prestataireId,

    @NotNull(message = "Le montant est obligatoire")
    @Positive(message = "Le montant du devis doit être strictement positif")
    BigDecimal montant,

    Boolean estConcurrent
) {}
