package com.immogest.ms.maintenanceservice.repository;

import com.immogest.ms.maintenanceservice.entity.Devis;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DevisRepository extends JpaRepository<Devis, Long> {
    List<Devis> findByOrdreInterventionIdOrderByDateDevisDesc(Long ordreInterventionId);
}
