package com.immogest.ms.maintenanceservice.repository;

import com.immogest.ms.maintenanceservice.entity.Prestataire;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PrestataireRepository extends JpaRepository<Prestataire, Long> {
    List<Prestataire> findByActifTrueOrderByNomAsc();
    List<Prestataire> findBySpecialiteIgnoreCaseAndActifTrueOrderByNomAsc(String specialite);
}
