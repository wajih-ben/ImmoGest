package com.immogest.ms.incidentservice.entity;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "incident")
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "reference", nullable = false, unique = true, length = 50)
    private String reference;

    @Column(name = "bien_id", nullable = false)
    private Long bienId;

    @Column(name = "bail_id", nullable = false)
    private Long bailId;

    @Column(name = "locataire_id", nullable = false)
    private Long locataireId;

    @Column(name = "technicien_id")
    private Long technicienId;

    @Column(name = "categorie", nullable = false, length = 60)
    private String categorie;

    @Column(name = "gravite", nullable = false, length = 20)
    private String gravite = "NORMALE";

    @Column(name = "statut", nullable = false, length = 30)
    private String statut = "DECLARE";

    @Column(name = "description", nullable = false)
    private String description;

    @Column(name = "alerte_grave_envoyee", nullable = false)
    private Boolean alerteGraveEnvoyee = false;

    @Column(name = "date_declaration", nullable = false, updatable = false)
    private LocalDateTime dateDeclaration;

    @Column(name = "date_cloture")
    private LocalDateTime dateCloture;

    @PrePersist
    void onCreate() {
        if (this.dateDeclaration == null) {
            this.dateDeclaration = LocalDateTime.now();
        }
        if (this.gravite == null) {
            this.gravite = "NORMALE";
        }
        if (this.statut == null) {
            this.statut = "DECLARE";
        }
        if (this.alerteGraveEnvoyee == null) {
            this.alerteGraveEnvoyee = false;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public Long getBienId() {
        return bienId;
    }

    public void setBienId(Long bienId) {
        this.bienId = bienId;
    }

    public Long getBailId() {
        return bailId;
    }

    public void setBailId(Long bailId) {
        this.bailId = bailId;
    }

    public Long getLocataireId() {
        return locataireId;
    }

    public void setLocataireId(Long locataireId) {
        this.locataireId = locataireId;
    }

    public Long getTechnicienId() {
        return technicienId;
    }

    public void setTechnicienId(Long technicienId) {
        this.technicienId = technicienId;
    }

    public String getCategorie() {
        return categorie;
    }

    public void setCategorie(String categorie) {
        this.categorie = categorie;
    }

    public String getGravite() {
        return gravite;
    }

    public void setGravite(String gravite) {
        this.gravite = gravite;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Boolean getAlerteGraveEnvoyee() {
        return alerteGraveEnvoyee;
    }

    public void setAlerteGraveEnvoyee(Boolean alerteGraveEnvoyee) {
        this.alerteGraveEnvoyee = alerteGraveEnvoyee;
    }

    public LocalDateTime getDateDeclaration() {
        return dateDeclaration;
    }

    public LocalDateTime getDateCloture() {
        return dateCloture;
    }

    public void setDateCloture(LocalDateTime dateCloture) {
        this.dateCloture = dateCloture;
    }
}
