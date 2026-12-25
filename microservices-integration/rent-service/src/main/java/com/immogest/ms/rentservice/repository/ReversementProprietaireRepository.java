package com.immogest.ms.rentservice.repository;

import com.immogest.ms.rentservice.entity.ReversementProprietaire;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReversementProprietaireRepository extends JpaRepository<ReversementProprietaire, Long> {

    Optional<ReversementProprietaire> findByProprietaireIdAndBienIdAndMoisAndAnnee(
        Long proprietaireId,
        Long bienId,
        Integer mois,
        Integer annee
    );

    List<ReversementProprietaire> findByProprietaireIdOrderByAnneeDescMoisDesc(Long proprietaireId);
}
