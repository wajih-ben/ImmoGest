package com.immogest.core.dto;

import java.time.LocalDate;
import java.util.List;

public record InspectionCreateRequest(Long bailId, Integer expectedBailVersion, String typeEdl,
                                      LocalDate dateEdl, String observations,
                                      List<InspectionLineRequest> lignes) {
}
