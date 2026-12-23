package com.immogest.core.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "etat_des_lieux")
public class EtatDesLieux {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "bail_id", nullable = false)
    private Bail bail;

    @Column(name = "type_edl", nullable = false)
    private String typeEdl;

    @Column(name = "date_edl", nullable = false)
    private LocalDate dateEdl;

    @Column(name = "observations")
    private String observations;

    @Column(name = "chemin_pdf")
    private String cheminPdf;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    public Long getId() {
        return id;
    }

    public Bail getBail() {
        return bail;
    }

    public void setBail(Bail bail) {
        this.bail = bail;
    }

    public String getTypeEdl() {
        return typeEdl;
    }

    public void setTypeEdl(String typeEdl) {
        this.typeEdl = typeEdl;
    }

    public LocalDate getDateEdl() {
        return dateEdl;
    }

    public void setDateEdl(LocalDate dateEdl) {
        this.dateEdl = dateEdl;
    }

    public String getObservations() {
        return observations;
    }

    public void setObservations(String observations) {
        this.observations = observations;
    }

    public String getCheminPdf() {
        return cheminPdf;
    }

    public void setCheminPdf(String cheminPdf) {
        this.cheminPdf = cheminPdf;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}

