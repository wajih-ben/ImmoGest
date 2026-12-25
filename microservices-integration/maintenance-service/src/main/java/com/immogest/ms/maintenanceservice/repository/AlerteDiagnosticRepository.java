package com.immogest.ms.maintenanceservice.repository;

import com.immogest.ms.maintenanceservice.entity.AlerteDiagnostic;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AlerteDiagnosticRepository extends JpaRepository<AlerteDiagnostic, Long> {
    List<AlerteDiagnostic> findByBienIdOrderByDateExpirationAsc(Long bienId);
    List<AlerteDiagnostic> findByDateExpirationBeforeAndAlerteEnvoyeeFalse(LocalDate date);
}
