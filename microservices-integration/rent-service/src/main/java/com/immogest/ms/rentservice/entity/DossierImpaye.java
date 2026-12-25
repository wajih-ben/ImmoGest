package com.immogest.ms.rentservice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "dossier_impaye")
public class DossierImpaye {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "appel_loyer_id", nullable = false, unique = true)
    private Long appelLoyerId;

    @Column(name = "bail_id", nullable = false)
    private Long bailId;

    @Column(name = "statut_garantie", nullable = false, length = 40)
    private String statutGarantie = "EN_ATTENTE_GARANTIE";

    @Column(name = "montant_couvert", nullable = false, precision = 12, scale = 2)
    private BigDecimal montantCouvert = BigDecimal.ZERO;

    @Column(name = "plafond_annuel_restant", precision = 12, scale = 2)
    private BigDecimal plafondAnnuelRestant;

    @Column(name = "procedure_recouvrement", nullable = false)
    private boolean procedureRecouvrement = false;

    @Column(name = "nb_tentatives_soap", nullable = false)
    private Integer nbTentativesSoap = 0;

    @Column(name = "date_maj", nullable = false)
    private LocalDateTime dateMaj;

    @PrePersist
    @PreUpdate
    void onUpdate() {
        this.dateMaj = LocalDateTime.now();
        if (this.statutGarantie == null) {
            this.statutGarantie = "EN_ATTENTE_GARANTIE";
        }
        if (this.montantCouvert == null) {
            this.montantCouvert = BigDecimal.ZERO;
        }
        if (this.nbTentativesSoap == null) {
            this.nbTentativesSoap = 0;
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

    public Long getBailId() {
        return bailId;
    }

    public void setBailId(Long bailId) {
        this.bailId = bailId;
    }

    public String getStatutGarantie() {
        return statutGarantie;
    }

    public void setStatutGarantie(String statutGarantie) {
        this.statutGarantie = statutGarantie;
    }

    public BigDecimal getMontantCouvert() {
        return montantCouvert;
    }

    public void setMontantCouvert(BigDecimal montantCouvert) {
        this.montantCouvert = montantCouvert;
    }

    public BigDecimal getPlafondAnnuelRestant() {
        return plafondAnnuelRestant;
    }

    public void setPlafondAnnuelRestant(BigDecimal plafondAnnuelRestant) {
        this.plafondAnnuelRestant = plafondAnnuelRestant;
    }

    public boolean isProcedureRecouvrement() {
        return procedureRecouvrement;
    }

    public void setProcedureRecouvrement(boolean procedureRecouvrement) {
        this.procedureRecouvrement = procedureRecouvrement;
    }

    public Integer getNbTentativesSoap() {
        return nbTentativesSoap;
    }

    public void setNbTentativesSoap(Integer nbTentativesSoap) {
        this.nbTentativesSoap = nbTentativesSoap;
    }

    public LocalDateTime getDateMaj() {
        return dateMaj;
    }

    public void setDateMaj(LocalDateTime dateMaj) {
        this.dateMaj = dateMaj;
    }
}
