package com.immogest.core.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "ligne_etat_lieux")
public class LigneEtatLieux {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "etat_des_lieux_id", nullable = false)
    private EtatDesLieux etatDesLieux;

    @Column(name = "piece", nullable = false)
    private String piece;

    @Column(name = "element", nullable = false)
    private String element;

    @Column(name = "etat", nullable = false)
    private String etat;

    @Column(name = "commentaire")
    private String commentaire;

    public Long getId() {
        return id;
    }

    public EtatDesLieux getEtatDesLieux() {
        return etatDesLieux;
    }

    public void setEtatDesLieux(EtatDesLieux etatDesLieux) {
        this.etatDesLieux = etatDesLieux;
    }

    public String getPiece() {
        return piece;
    }

    public void setPiece(String piece) {
        this.piece = piece;
    }

    public String getElement() {
        return element;
    }

    public void setElement(String element) {
        this.element = element;
    }

    public String getEtat() {
        return etat;
    }

    public void setEtat(String etat) {
        this.etat = etat;
    }

    public String getCommentaire() {
        return commentaire;
    }

    public void setCommentaire(String commentaire) {
        this.commentaire = commentaire;
    }
}

