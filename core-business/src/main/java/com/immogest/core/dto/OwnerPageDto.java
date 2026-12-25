package com.immogest.core.dto;

import java.util.List;

/** Paged owners in one manager's exclusive direct portfolio. */
public record OwnerPageDto(List<OwnerSummaryDto> items, long total, int page, int pageSize) {
}
