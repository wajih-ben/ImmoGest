package com.immogest.core.dto;

import java.time.LocalDate;
import java.util.List;

public record InspectionDto(Long id, Long bailId, Integer bailVersion, String typeEdl, LocalDate dateEdl,
                            String observations, List<InspectionLineRequest> lignes) {
}
