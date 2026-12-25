package com.immogest.ms.maintenanceservice.repository;

import com.immogest.ms.maintenanceservice.entity.OrdreIntervention;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrdreInterventionRepository extends JpaRepository<OrdreIntervention, Long> {
    Page<OrdreIntervention> findByBienIdOrderByDateCreationDesc(Long bienId, Pageable pageable);
    List<OrdreIntervention> findByBienIdOrderByDateCreationDesc(Long bienId);
    List<OrdreIntervention> findByBienIdAndDateCreationBetweenOrderByDateCreationDesc(
        Long bienId, LocalDateTime start, LocalDateTime end
    );
}
