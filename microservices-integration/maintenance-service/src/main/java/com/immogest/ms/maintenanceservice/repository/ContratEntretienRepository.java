package com.immogest.ms.maintenanceservice.repository;

import com.immogest.ms.maintenanceservice.entity.ContratEntretien;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ContratEntretienRepository extends JpaRepository<ContratEntretien, Long> {
    boolean existsByReference(String reference);
    List<ContratEntretien> findByBienIdOrderByDateDebutDesc(Long bienId);
    List<ContratEntretien> findByPrestataireIdOrderByDateDebutDesc(Long prestataireId);
}
