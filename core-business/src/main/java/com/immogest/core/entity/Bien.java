package com.immogest.core.entity;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "bien")
@Inheritance(strategy = InheritanceType.JOINED)
@DiscriminatorColumn(name = "type_discriminant", discriminatorType = DiscriminatorType.STRING)
@NamedQuery(name = "Bien.findByReference", query = "SELECT b FROM Bien b WHERE b.reference = :reference")
public abstract class Bien {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "reference", nullable = false)
    private String reference;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "type_bien_id")
    private TypeBien typeBien;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "proprietaire_id", nullable = false)
    private Proprietaire proprietaire;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "mandat_id")
    private MandatGestion mandat;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "gestionnaire_id", nullable = false)
    private Utilisateur gestionnaire;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "residence_id")
    private Residence residence;

    @Embedded
    private Adresse adresse;

    @Column(name = "surface", nullable = false)
    private BigDecimal surface;

    @Column(name = "nb_pieces", nullable = false)
    private Integer nbPieces;

    @Column(name = "loyer_base", nullable = false)
    private BigDecimal loyerBase;

    @Column(name = "charges", nullable = false)
    private BigDecimal charges = BigDecimal.ZERO;

    @Column(name = "statut", nullable = false)
    private String statut = "DISPONIBLE";

    @Version
    @Column(name = "version", nullable = false)
    private Integer version;

    @Column(name = "created_at", insertable = false, updatable = false)
    private LocalDateTime createdAt;

    @OneToMany(mappedBy = "bien")
    private List<DocumentBien> documents = new ArrayList<>();

    @OneToMany(mappedBy = "bien")
    private List<Visite> visites = new ArrayList<>();

    @OneToMany(mappedBy = "bien")
    private List<Candidature> candidatures = new ArrayList<>();

    @PrePersist
    private void applyDefaults() {
        if (charges == null) {
            charges = BigDecimal.ZERO;
        }
        if (statut == null) {
            statut = "DISPONIBLE";
        }
    }

    public Long getId() {
        return id;
    }

    public String getReference() {
        return reference;
    }

    public void setReference(String reference) {
        this.reference = reference;
    }

    public TypeBien getTypeBien() {
        return typeBien;
    }

    public void setTypeBien(TypeBien typeBien) {
        this.typeBien = typeBien;
    }

    public Proprietaire getProprietaire() {
        return proprietaire;
    }

    public void setProprietaire(Proprietaire proprietaire) {
        this.proprietaire = proprietaire;
    }

    public MandatGestion getMandat() {
        return mandat;
    }

    public void setMandat(MandatGestion mandat) {
        this.mandat = mandat;
    }

    public Utilisateur getGestionnaire() {
        return gestionnaire;
    }

    public void setGestionnaire(Utilisateur gestionnaire) {
        this.gestionnaire = gestionnaire;
    }

    public Residence getResidence() {
        return residence;
    }

    public void setResidence(Residence residence) {
        this.residence = residence;
    }

    public Adresse getAdresse() {
        return adresse;
    }

    public void setAdresse(Adresse adresse) {
        this.adresse = adresse;
    }

    public BigDecimal getSurface() {
        return surface;
    }

    public void setSurface(BigDecimal surface) {
        this.surface = surface;
    }

    public Integer getNbPieces() {
        return nbPieces;
    }

    public void setNbPieces(Integer nbPieces) {
        this.nbPieces = nbPieces;
    }

    public BigDecimal getLoyerBase() {
        return loyerBase;
    }

    public void setLoyerBase(BigDecimal loyerBase) {
        this.loyerBase = loyerBase;
    }

    public BigDecimal getCharges() {
        return charges;
    }

    public void setCharges(BigDecimal charges) {
        this.charges = charges;
    }

    public String getStatut() {
        return statut;
    }

    public void setStatut(String statut) {
        this.statut = statut;
    }

    public Integer getVersion() {
        return version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public List<DocumentBien> getDocuments() {
        return documents;
    }

    public List<Visite> getVisites() {
        return visites;
    }

    public List<Candidature> getCandidatures() {
        return candidatures;
    }
}

