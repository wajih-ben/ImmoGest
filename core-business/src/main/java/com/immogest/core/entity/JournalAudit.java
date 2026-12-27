package com.immogest.core.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * RM-08 : Journal d'audit append-only (table journal_audit protegee par trigger PostgreSQL).
 */
@Entity
@Table(name = "journal_audit")
public class JournalAudit {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "utilisateur_login", nullable = false, length = 100)
    private String utilisateurLogin;

    @Column(name = "action", nullable = false, length = 50)
    private String action;

    @Column(name = "entite", nullable = false, length = 100)
    private String entite;

    @Column(name = "entite_id")
    private Long entiteId;

    @Column(name = "details")
    private String details;

    @Column(name = "adresse_ip", nullable = false, length = 64)
    private String adresseIp;

    @Column(name = "date_action", nullable = false, updatable = false)
    private Instant dateAction;

    @PrePersist
    void onCreate() {
        if (dateAction == null) {
            dateAction = Instant.now();
        }
        if (utilisateurLogin == null || utilisateurLogin.isBlank()) {
            utilisateurLogin = "system";
        }
        if (adresseIp == null || adresseIp.isBlank()) {
            adresseIp = "internal";
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getUtilisateurLogin() {
        return utilisateurLogin;
    }

    public void setUtilisateurLogin(String utilisateurLogin) {
        this.utilisateurLogin = utilisateurLogin;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public String getEntite() {
        return entite;
    }

    public void setEntite(String entite) {
        this.entite = entite;
    }

    public Long getEntiteId() {
        return entiteId;
    }

    public void setEntiteId(Long entiteId) {
        this.entiteId = entiteId;
    }

    public String getDetails() {
        return details;
    }

    public void setDetails(String details) {
        this.details = details;
    }

    public String getAdresseIp() {
        return adresseIp;
    }

    public void setAdresseIp(String adresseIp) {
        this.adresseIp = adresseIp;
    }

    public Instant getDateAction() {
        return dateAction;
    }

    public void setDateAction(Instant dateAction) {
        this.dateAction = dateAction;
    }
}
