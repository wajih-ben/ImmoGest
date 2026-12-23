package com.immogest.core.dto;

import java.time.LocalDate;
import java.util.List;

public record InspectionUpdateRequest(Long inspectionId, Integer expectedBailVersion,
                                      LocalDate dateEdl, String observations,
                                      List<InspectionLineRequest> lignes) {
}
