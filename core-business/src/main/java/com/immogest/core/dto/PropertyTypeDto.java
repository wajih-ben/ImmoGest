package com.immogest.core.dto;

/** Public reference data; no JPA entity is exposed to E2. */
public record PropertyTypeDto(Long id, String code, String libelle) {
}
