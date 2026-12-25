package com.immogest.ms.rentservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;

public record PaiementRequest(
    @NotNull(message = "appelLoyerId est obligatoire")
    Long appelLoyerId,
    @NotNull(message = "montant est obligatoire")
    BigDecimal montant,
    @NotBlank(message = "modePaiement est obligatoire")
    String modePaiement,
    String refTransaction
) {
}
