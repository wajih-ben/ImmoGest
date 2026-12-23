package com.immogest.core.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "appartement")
@DiscriminatorValue("APPARTEMENT")
@PrimaryKeyJoinColumn(name = "id")
public class Appartement extends Bien {

    @Column(name = "etage")
    private Integer etage;

    @Column(name = "ascenseur", nullable = false)
    private Boolean ascenseur = false;

    @Column(name = "balcon", nullable = false)
    private Boolean balcon = false;

    public Integer getEtage() {
        return etage;
    }

    public void setEtage(Integer etage) {
        this.etage = etage;
    }

    public Boolean getAscenseur() {
        return ascenseur;
    }

    public void setAscenseur(Boolean ascenseur) {
        this.ascenseur = ascenseur;
    }

    public Boolean getBalcon() {
        return balcon;
    }

    public void setBalcon(Boolean balcon) {
        this.balcon = balcon;
    }
}

