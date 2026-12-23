package com.immogest.core.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "local_commercial")
@DiscriminatorValue("LOCAL")
@PrimaryKeyJoinColumn(name = "id")
public class LocalCommercial extends Bien {

    @Column(name = "activite_autorisee")
    private String activiteAutorisee;

    @Column(name = "vitrine", nullable = false)
    private Boolean vitrine = false;

    public String getActiviteAutorisee() {
        return activiteAutorisee;
    }

    public void setActiviteAutorisee(String activiteAutorisee) {
        this.activiteAutorisee = activiteAutorisee;
    }

    public Boolean getVitrine() {
        return vitrine;
    }

    public void setVitrine(Boolean vitrine) {
        this.vitrine = vitrine;
    }
}

