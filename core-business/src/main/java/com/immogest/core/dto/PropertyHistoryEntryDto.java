package com.immogest.core.dto;

import java.time.LocalDate;

/** Core-owned dated event for a property's history. */
public record PropertyHistoryEntryDto(String type, Long entityId, LocalDate date,
                                      String reference, String status) {
}
