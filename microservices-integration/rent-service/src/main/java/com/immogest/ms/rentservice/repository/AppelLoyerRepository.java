package com.immogest.ms.rentservice.repository;

import com.immogest.ms.rentservice.entity.AppelLoyer;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AppelLoyerRepository extends JpaRepository<AppelLoyer, Long> {
    boolean existsByBailIdAndMoisAndAnnee(Long bailId, Integer mois, Integer annee);
    Optional<AppelLoyer> findByBailIdAndMoisAndAnnee(Long bailId, Integer mois, Integer annee);
    Page<AppelLoyer> findByBailIdOrderByAnneeDescMoisDesc(Long bailId, Pageable pageable);
    Page<AppelLoyer> findAllByOrderByAnneeDescMoisDesc(Pageable pageable);
    List<AppelLoyer> findByBailIdOrderByAnneeDescMoisDesc(Long bailId);
    List<AppelLoyer> findByStatutInAndDateEcheanceBefore(List<String> statuts, LocalDate dateReference);
}
