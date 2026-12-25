package com.immogest.core.dto;

import java.time.LocalDateTime;

/** Counts for the authenticated manager's direct portfolio. */
public record DashboardIndicatorsDto(long availableProperties, long reservedProperties,
                                     long rentedProperties, long visitsToday,
                                     long applicationsToReview, long activeLeases,
                                     LocalDateTime generatedAt) {
}
