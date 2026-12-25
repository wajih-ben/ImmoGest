package com.immogest.ms.rentservice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@Table(name = "reversement_proprietaire")
public class ReversementProprietaire {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "proprietaire_id", nullable = false)
    private Long proprietaireId;

    @Column(name = "bien_id", nullable = false)
    private Long bienId;

    @Column(name = "mois", nullable = false)
    private Integer mois;

    @Column(name = "annee", nullable = false)
    private Integer annee;

    @Column(name = "montant_brut", nullable = false, precision = 12, scale = 2)
    private BigDecimal montantBrut;

    @Column(name = "honoraires_agence", nullable = false, precision = 12, scale = 2)
    private BigDecimal honorairesAgence;

    @Column(name = "montant_net", nullable = false, precision = 12, scale = 2)
    private BigDecimal montantNet;

    @Column(name = "statut", nullable = false, length = 30)
    private String statut = "PREPARE";

    @Column(name = "date_reversement")
    private LocalDate dateReversement;

    @PrePersist
    void onCreate() {
        if (this.statut == null) {
            this.statut = "PREPARE";
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getProprietaireId() {
        return proprietaireId;
    }

    public void setProprietaireId(Long proprietaireId) {
        this.proprietaireId = proprietaireId;
    }

    public Long getBienId() {
        return bienId;
    }

    public void setBienId(Long bienId) {
        this.bienId = bienId;
    }

    public Integer getMois() {
        return mois;
    }

    public void setMois(Integer mois) {
        this.mois = mois;
    }

    public Integer getAnnee() {
        return annee;
    }

    public void setAnnee(Integer annee) {
        this.annee = annee;
    }

    public BigDecimal getMontantBrut() {
        return montantBrut;
    }

    public void setMontantBrut(BigDecimal montantBrut) {
        this.montantBrut = montantBrut;
    }

    public BigDecimal getHonorairesAgence() {
        return honorairesAgence;
    }

    public void setHonorairesAgence(BigDecimal honorairesAgence) {
        this.honorairesAgence = honorairesAgence;
    }

    public BigDecimal getMontantNet() {
        return montantNet;
    }

    public void setMontantNet(BigDecimal montantNet) {
        this.montantNet = montantNet;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public LocalDate getDateReversement() {
        return dateReversement;
    }

    public void setDateReversement(LocalDate dateReversement) {
        this.dateReversement = dateReversement;
    }
}
