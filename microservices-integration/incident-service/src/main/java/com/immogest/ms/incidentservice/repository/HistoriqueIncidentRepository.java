package com.immogest.ms.incidentservice.repository;

import com.immogest.ms.incidentservice.entity.HistoriqueIncident;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HistoriqueIncidentRepository extends JpaRepository<HistoriqueIncident, Long> {
    List<HistoriqueIncident> findByIncidentIdOrderByDateChangementAsc(Long incidentId);
}
