package com.immogest.core.dto;

import java.time.LocalDate;

/** Metadata returned to E2; the private storage path is deliberately excluded. */
public record DocumentBienDto(
        Long id,
        Long bienId,
        String categorie,
        String nomOriginal,
        String typeMime,
        long tailleOctets,
        LocalDate dateExpiration
) {
}
