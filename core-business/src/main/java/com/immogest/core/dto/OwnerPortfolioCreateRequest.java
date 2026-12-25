package com.immogest.core.dto;

/** Creates an owner, first mandate and first property in one transaction. */
public record OwnerPortfolioCreateRequest(OwnerMandateCreateRequest owner,
                                          BienCreateRequest firstProperty) {
}
