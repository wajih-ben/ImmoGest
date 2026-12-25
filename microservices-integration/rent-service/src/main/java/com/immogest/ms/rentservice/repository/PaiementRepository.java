package com.immogest.ms.rentservice.repository;

import com.immogest.ms.rentservice.entity.Paiement;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaiementRepository extends JpaRepository<Paiement, Long> {

    List<Paiement> findByAppelLoyerIdOrderByDatePaiementDesc(Long appelLoyerId);

    @Query("SELECT COALESCE(SUM(p.montant), 0) FROM Paiement p WHERE p.appelLoyerId = :appelLoyerId")
    BigDecimal sumMontantByAppelLoyerId(@Param("appelLoyerId") Long appelLoyerId);
}
