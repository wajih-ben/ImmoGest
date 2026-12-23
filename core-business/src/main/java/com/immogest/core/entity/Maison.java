package com.immogest.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;



@Entity
@Table(name = "maison")
@DiscriminatorValue("MAISON")
@PrimaryKeyJoinColumn(name = "id")
public class Maison extends Bien {

    @Column(name = "surface_jardin")
    private BigDecimal surfaceJardin;

    @Column(name = "garage", nullable = false)
    private Boolean garage = false;

    public BigDecimal getSurfaceJardin() {
        return surfaceJardin;
    }

    public void setSurfaceJardin(BigDecimal surfaceJardin) {
        this.surfaceJardin = surfaceJardin;
    }

    public Boolean getGarage() {
        return garage;
    }

    public void setGarage(Boolean garage) {
        this.garage = garage;
    }
}

