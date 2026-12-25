package com.immogest.ms.maintenanceservice.dto;

import java.math.BigDecimal;
import java.util.List;

public record HistoriqueCoutsBienDto(
    Long bienId,
    long totalInterventions,
    long interventionsTerminees,
    BigDecimal coutTotalInterventions,
    List<OrdreInterventionDto> interventions
) {}
