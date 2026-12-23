package com.immogest.core.dto;

import java.math.BigDecimal;

/** F-01 input. Subtype fields are optional unless required by the selected type. */
public record BienCreateRequest(
        String reference,
        String type,
        Long proprietaireId,
        Long mandatId,
        Long typeBienId,
        Long residenceId,
        String rue,
        String ville,
        String quartier,
        String codePostal,
        BigDecimal surface,
        Integer nbPieces,
        BigDecimal loyerBase,
        BigDecimal charges,
        Integer etage,
        Boolean ascenseur,
        Boolean balcon,
        BigDecimal surfaceJardin,
        Boolean garage,
        String activiteAutorisee,
        Boolean vitrine
) {
}
