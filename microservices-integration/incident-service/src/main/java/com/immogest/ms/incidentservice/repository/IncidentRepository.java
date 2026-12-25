package com.immogest.ms.incidentservice.repository;

import com.immogest.ms.incidentservice.entity.Incident;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface IncidentRepository extends JpaRepository<Incident, Long> {
    Page<Incident> findByBienIdOrderByDateDeclarationDesc(Long bienId, Pageable pageable);
    Page<Incident> findByLocataireIdOrderByDateDeclarationDesc(Long locataireId, Pageable pageable);

    @Query("SELECT i FROM Incident i WHERE i.statut <> 'CLOTURE' ORDER BY CASE WHEN i.gravite = 'GRAVE' THEN 0 ELSE 1 END, i.dateDeclaration ASC")
    List<Incident> findActivePrioritaires();
}
