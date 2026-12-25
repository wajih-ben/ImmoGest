package com.immogest.core.dto;

/** IDs committed by the atomic first-property workflow. */
public record OwnerPortfolioCreatedDto(Long ownerId, Long mandateId, Long bienId) {
}
