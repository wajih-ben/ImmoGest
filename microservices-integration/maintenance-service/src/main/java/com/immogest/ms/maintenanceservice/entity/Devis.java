package com.immogest.ms.maintenanceservice.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "devis")
public class Devis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "ordre_intervention_id", nullable = false)
    private OrdreIntervention ordreIntervention;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "prestataire_id", nullable = false)
    private Prestataire prestataire;

    @Column(name = "montant", nullable = false, precision = 12, scale = 2)
    private BigDecimal montant;

    @Column(name = "est_concurrent", nullable = false)
    private Boolean estConcurrent = false;

    @Column(name = "valide_proprietaire", nullable = false)
    private Boolean valideProprietaire = false;

    @Column(name = "statut", nullable = false, length = 30)
    private String statut = "SOUMIS";

    @Column(name = "date_devis", nullable = false, updatable = false)
    private LocalDateTime dateDevis;

    @PrePersist
    void onCreate() {
        if (this.dateDevis == null) {
            this.dateDevis = LocalDateTime.now();
        }
        if (this.estConcurrent == null) {
            this.estConcurrent = false;
        }
        if (this.valideProprietaire == null) {
            this.valideProprietaire = false;
        }
        if (this.statut == null) {
            this.statut = "SOUMIS";
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public OrdreIntervention getOrdreIntervention() {
        return ordreIntervention;
    }

    public void setOrdreIntervention(OrdreIntervention ordreIntervention) {
        this.ordreIntervention = ordreIntervention;
    }

    public Prestataire getPrestataire() {
        return prestataire;
    }

    public void setPrestataire(Prestataire prestataire) {
        this.prestataire = prestataire;
    }

    public BigDecimal getMontant() {
        return montant;
    }

    public void setMontant(BigDecimal montant) {
        this.montant = montant;
    }

    public Boolean getEstConcurrent() {
        return estConcurrent;
    }

    public void setEstConcurrent(Boolean estConcurrent) {
        this.estConcurrent = estConcurrent;
    }

    public Boolean getValideProprietaire() {
        return valideProprietaire;
    }

    public void setValideProprietaire(Boolean valideProprietaire) {
        this.valideProprietaire = valideProprietaire;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public LocalDateTime getDateDevis() {
        return dateDevis;
    }
}
