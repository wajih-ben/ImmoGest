package com.immogest.ms.incidentservice.repository;

import com.immogest.ms.incidentservice.entity.Incident;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
    Page<Incident> findByBienIdOrderByDateDeclarationDesc(Long bienId, Pageable pageable);
    Page<Incident> findByLocataireIdOrderByDateDeclarationDesc(Long locataireId, Pageable pageable);
}
