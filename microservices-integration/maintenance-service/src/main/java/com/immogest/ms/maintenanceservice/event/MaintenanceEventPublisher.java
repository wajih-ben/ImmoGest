package com.immogest.ms.maintenanceservice.event;

import java.math.BigDecimal;
import java.time.LocalDate;

public interface MaintenanceEventPublisher {
    void publishDevisEleveSoumis(Long devisId, Long ordreInterventionId, Long bienId, BigDecimal montant);
    void publishDiagnosticExpire(Long bienId, String typeDiagnostic, LocalDate dateExpiration);
}
