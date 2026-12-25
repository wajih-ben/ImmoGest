package com.immogest.ms.maintenanceservice.entity;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "alerte_diagnostic")
public class AlerteDiagnostic {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "bien_id", nullable = false)
    private Long bienId;

    @Column(name = "type_diagnostic", nullable = false, length = 80)
    private String typeDiagnostic;

    @Column(name = "date_expiration", nullable = false)
    private LocalDate dateExpiration;

    @Column(name = "bloquant_location", nullable = false)
    private Boolean bloquantLocation = true;

    @Column(name = "alerte_envoyee", nullable = false)
    private Boolean alerteEnvoyee = false;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    @PreUpdate
    void onSave() {
        this.updatedAt = LocalDateTime.now();
        if (this.bloquantLocation == null) {
            this.bloquantLocation = true;
        }
        if (this.alerteEnvoyee == null) {
            this.alerteEnvoyee = false;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getBienId() {
        return bienId;
    }

    public void setBienId(Long bienId) {
        this.bienId = bienId;
    }

    public String getTypeDiagnostic() {
        return typeDiagnostic;
    }

    public void setTypeDiagnostic(String typeDiagnostic) {
        this.typeDiagnostic = typeDiagnostic;
    }

    public LocalDate getDateExpiration() {
        return dateExpiration;
    }

    public void setDateExpiration(LocalDate dateExpiration) {
        this.dateExpiration = dateExpiration;
    }

    public Boolean getBloquantLocation() {
        return bloquantLocation;
    }

    public void setBloquantLocation(Boolean bloquantLocation) {
        this.bloquantLocation = bloquantLocation;
    }

    public Boolean getAlerteEnvoyee() {
        return alerteEnvoyee;
    }

    public void setAlerteEnvoyee(Boolean alerteEnvoyee) {
        this.alerteEnvoyee = alerteEnvoyee;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}
