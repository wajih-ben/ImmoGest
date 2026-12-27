package com.immogest.core.dto;

import java.time.LocalDate;

public record DelegationDto(
        Long id,
        Long gestionnaireSourceId,
        String gestionnaireSourceNom,
        Long gestionnaireCibleId,
        String gestionnaireCibleNom,
        LocalDate dateDebut,
        LocalDate dateFin,
        String motif,
        boolean active
) {
}
