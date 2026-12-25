package com.immogest.ms.rentservice.repository;

import com.immogest.ms.rentservice.entity.DossierImpaye;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DossierImpayeRepository extends JpaRepository<DossierImpaye, Long> {

    Optional<DossierImpaye> findByAppelLoyerId(Long appelLoyerId);

    List<DossierImpaye> findByBailIdOrderByDateMajDesc(Long bailId);

    long countByBailId(Long bailId);

    List<DossierImpaye> findByStatutGarantie(String statutGarantie);
}
