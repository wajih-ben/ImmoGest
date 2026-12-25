package com.immogest.core.dto;

/** Owner selector projection without banking or address details. */
public record OwnerSummaryDto(Long id, String nom, String prenom, String email) {
}
