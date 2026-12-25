package com.immogest.ms.rentservice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "paiement")
public class Paiement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "appel_loyer_id", nullable = false)
    private Long appelLoyerId;

    @Column(name = "montant", nullable = false, precision = 12, scale = 2)
    private BigDecimal montant;

    @Column(name = "mode_paiement", nullable = false, length = 30)
    private String modePaiement;

    @Column(name = "ref_transaction", length = 100)
    private String refTransaction;

    @Column(name = "ref_quittance_pdf", length = 500)
    private String refQuittancePdf;

    @Column(name = "date_paiement", nullable = false, updatable = false)
    private LocalDateTime datePaiement;

    @PrePersist
    void onCreate() {
        if (this.datePaiement == null) {
            this.datePaiement = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getAppelLoyerId() {
        return appelLoyerId;
    }

    public void setAppelLoyerId(Long appelLoyerId) {
        this.appelLoyerId = appelLoyerId;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public void setMontant(BigDecimal montant) {
        this.montant = montant;
    }

    public String getModePaiement() {
        return modePaiement;
    }

    public void setModePaiement(String modePaiement) {
        this.modePaiement = modePaiement;
    }

    public String getRefTransaction() {
        return refTransaction;
    }

    public void setRefTransaction(String refTransaction) {
        this.refTransaction = refTransaction;
    }

    public String getRefQuittancePdf() {
        return refQuittancePdf;
    }

    public void setRefQuittancePdf(String refQuittancePdf) {
        this.refQuittancePdf = refQuittancePdf;
    }

    public LocalDateTime getDatePaiement() {
        return datePaiement;
    }

    public void setDatePaiement(LocalDateTime datePaiement) {
        this.datePaiement = datePaiement;
    }
}
