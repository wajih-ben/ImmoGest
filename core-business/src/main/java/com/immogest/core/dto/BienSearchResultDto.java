package com.immogest.core.dto;

import java.util.List;

public record BienSearchResultDto(
        List<BienSummaryDto> items,
        long total,
        int page,
        int pageSize
) {
    public BienSearchResultDto {
        items = List.copyOf(items);
    }
}
