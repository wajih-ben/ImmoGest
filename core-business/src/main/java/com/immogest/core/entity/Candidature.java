package com.immogest.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "candidature")
@NamedQuery(name = "Candidature.findExpiredOffers", query = "SELECT c FROM Candidature c WHERE c.statut = 'RETENUE' AND c.dateLimiteSignature <= :now")
public class Candidature {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bien_id", nullable = false)
    private Bien bien;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "candidat_id", nullable = false)
    private Candidat candidat;

    @Column(name = "revenus_foyer", nullable = false)
    private BigDecimal revenusFoyer;

    @Column(name = "a_garant", nullable = false)
    private Boolean aGarant = false;

    @Column(name = "nom_garant")
    private String nomGarant;

    @Column(name = "revenus_garant")
    private BigDecimal revenusGarant;

    @Column(name = "statut", nullable = false)
    private String statut = "BROUILLON";

    @Column(name = "rang_attente")
    private Integer rangAttente;

    @Column(name = "justification_forcage")
    private String justificationForcage;

    @Column(name = "date_proposition")
    private LocalDateTime dateProposition;

    @Column(name = "date_limite_signature")
    private LocalDateTime dateLimiteSignature;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public Bien getBien() {
        return bien;
    }

    public void setBien(Bien bien) {
        this.bien = bien;
    }

    public Candidat getCandidat() {
        return candidat;
    }

    public void setCandidat(Candidat candidat) {
        this.candidat = candidat;
    }

    public BigDecimal getRevenusFoyer() {
        return revenusFoyer;
    }

    public void setRevenusFoyer(BigDecimal revenusFoyer) {
        this.revenusFoyer = revenusFoyer;
    }

    public Boolean getAGarant() {
        return aGarant;
    }

    public void setAGarant(Boolean aGarant) {
        this.aGarant = aGarant;
    }

    public String getNomGarant() {
        return nomGarant;
    }

    public void setNomGarant(String nomGarant) {
        this.nomGarant = nomGarant;
    }

    public BigDecimal getRevenusGarant() {
        return revenusGarant;
    }

    public void setRevenusGarant(BigDecimal revenusGarant) {
        this.revenusGarant = revenusGarant;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public Integer getRangAttente() {
        return rangAttente;
    }

    public void setRangAttente(Integer rangAttente) {
        this.rangAttente = rangAttente;
    }

    public String getJustificationForcage() {
        return justificationForcage;
    }

    public void setJustificationForcage(String justificationForcage) {
        this.justificationForcage = justificationForcage;
    }

    public LocalDateTime getDateProposition() {
        return dateProposition;
    }

    public void setDateProposition(LocalDateTime dateProposition) {
        this.dateProposition = dateProposition;
    }

    public LocalDateTime getDateLimiteSignature() {
        return dateLimiteSignature;
    }

    public void setDateLimiteSignature(LocalDateTime dateLimiteSignature) {
        this.dateLimiteSignature = dateLimiteSignature;
    }

    public Integer getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}

