package com.immogest.ms.rentservice.dto;

import java.util.List;

public record ScheduleCreatedDto(
    Long bailId,
    int totalAppels,
    int nouveauxAppels,
    int dejaExistants,
    boolean alreadyExisted,
    List<AppelLoyerDto> appels
) {
}
