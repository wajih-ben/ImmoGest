package com.immogest.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "bail")
public class Bail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "reference", nullable = false)
    private String reference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bien_id", nullable = false)
    private Bien bien;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "locataire_id", nullable = false)
    private Candidat locataire;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidature_id")
    private Candidature candidature;

    @Column(name = "date_debut", nullable = false)
    private LocalDate dateDebut;

    @Column(name = "date_fin", nullable = false)
    private LocalDate dateFin;

    @Column(name = "loyer_mensuel", nullable = false)
    private BigDecimal loyerMensuel;

    @Column(name = "charges_mensuelles", nullable = false)
    private BigDecimal chargesMensuelles = BigDecimal.ZERO;

    @Column(name = "depot_garantie", nullable = false)
    private BigDecimal depotGarantie;

    @Column(name = "derniere_revision")
    private LocalDate derniereRevision;

    @Column(name = "indice_revision")
    private BigDecimal indiceRevision;

    @Column(name = "statut", nullable = false)
    private String statut = "ACTIF";

    @Column(name = "chemin_pdf")
    private String cheminPdf;

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public Bien getBien() {
        return bien;
    }

    public void setBien(Bien bien) {
        this.bien = bien;
    }

    public Candidat getLocataire() {
        return locataire;
    }

    public void setLocataire(Candidat locataire) {
        this.locataire = locataire;
    }

    public Candidature getCandidature() {
        return candidature;
    }

    public void setCandidature(Candidature candidature) {
        this.candidature = candidature;
    }

    public LocalDate getDateDebut() {
        return dateDebut;
    }

    public void setDateDebut(LocalDate dateDebut) {
        this.dateDebut = dateDebut;
    }

    public LocalDate getDateFin() {
        return dateFin;
    }

    public void setDateFin(LocalDate dateFin) {
        this.dateFin = dateFin;
    }

    public BigDecimal getLoyerMensuel() {
        return loyerMensuel;
    }

    public void setLoyerMensuel(BigDecimal loyerMensuel) {
        this.loyerMensuel = loyerMensuel;
    }

    public BigDecimal getChargesMensuelles() {
        return chargesMensuelles;
    }

    public void setChargesMensuelles(BigDecimal chargesMensuelles) {
        this.chargesMensuelles = chargesMensuelles;
    }

    public BigDecimal getDepotGarantie() {
        return depotGarantie;
    }

    public void setDepotGarantie(BigDecimal depotGarantie) {
        this.depotGarantie = depotGarantie;
    }

    public LocalDate getDerniereRevision() {
        return derniereRevision;
    }

    public void setDerniereRevision(LocalDate derniereRevision) {
        this.derniereRevision = derniereRevision;
    }

    public BigDecimal getIndiceRevision() {
        return indiceRevision;
    }

    public void setIndiceRevision(BigDecimal indiceRevision) {
        this.indiceRevision = indiceRevision;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public String getCheminPdf() {
        return cheminPdf;
    }

    public void setCheminPdf(String cheminPdf) {
        this.cheminPdf = cheminPdf;
    }

    public Integer getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}

