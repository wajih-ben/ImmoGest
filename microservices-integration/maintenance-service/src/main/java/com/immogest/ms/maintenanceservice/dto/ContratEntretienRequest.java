package com.immogest.ms.maintenanceservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ContratEntretienRequest(
    @NotNull(message = "Le prestataire est obligatoire")
    Long prestataireId,

    @NotNull(message = "Le bien est obligatoire")
    Long bienId,

    @NotBlank(message = "La référence est obligatoire")
    @Size(max = 50)
    String reference,

    @NotNull(message = "La date de début est obligatoire")
    LocalDate dateDebut,

    @NotNull(message = "La date de fin est obligatoire")
    LocalDate dateFin,

    @NotNull(message = "Le montant annuel est obligatoire")
    @Positive(message = "Le montant annuel doit être strictement positif")
    BigDecimal montantAnnuel
) {}
