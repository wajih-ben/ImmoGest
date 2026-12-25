package com.immogest.core.dto;

import java.math.BigDecimal;

/** Manager-only property details, including the version required by commands. */
public record BienDetailsDto(Long id, String reference, String type,
                             Long proprietaireId, Long mandatId, Long typeBienId, Long residenceId,
                             String rue, String ville, String quartier, String codePostal,
                             BigDecimal surface, Integer nbPieces, BigDecimal loyerBase,
                             BigDecimal charges, String statut, Integer version,
                             Integer etage, Boolean ascenseur, Boolean balcon,
                             BigDecimal surfaceJardin, Boolean garage,
                             String activiteAutorisee, Boolean vitrine) {
}
