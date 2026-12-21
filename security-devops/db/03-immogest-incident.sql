-- ==============================================================================
-- ImmoGest — Base 3 : immogest_incident (PostgreSQL / Neon)
-- Périmètre : Microservice incident-service (E3)
-- Modules : F-19 à F-21 | Règle : RM-05
-- Note : bien_id, bail_id, locataire_id, technicien_id sont des IDs logiques
-- ==============================================================================

CREATE TABLE IF NOT EXISTS incident (
    id                  BIGSERIAL PRIMARY KEY,
    reference           VARCHAR(50)  NOT NULL UNIQUE,
    bien_id             BIGINT       NOT NULL,
    bail_id             BIGINT       NOT NULL,
    locataire_id        BIGINT       NOT NULL,
    technicien_id       BIGINT,
    categorie           VARCHAR(60)  NOT NULL, -- DEGAT_EAUX, FUITE_GAZ, PANNE_ELEC, AUTRE
    gravite             VARCHAR(20)  NOT NULL DEFAULT 'NORMALE', -- NORMALE, GRAVE (RM-05)
    statut              VARCHAR(30)  NOT NULL DEFAULT 'DECLARE', -- DECLARE, QUALIFIE, AFFECTE, RESOLU, CLOTURE
    description         TEXT         NOT NULL,
    alerte_grave_envoyee BOOLEAN     NOT NULL DEFAULT FALSE,
    date_declaration    TIMESTAMP    NOT NULL DEFAULT NOW(),
    date_cloture        TIMESTAMP
);

CREATE TABLE IF NOT EXISTS historique_incident (
    id              BIGSERIAL PRIMARY KEY,
    incident_id     BIGINT       NOT NULL REFERENCES incident(id) ON DELETE CASCADE,
    ancien_statut   VARCHAR(30),
    nouveau_statut  VARCHAR(30)  NOT NULL,
    auteur_id       VARCHAR(100) NOT NULL,
    commentaire     TEXT,
    date_changement TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_incident_statut_gravite ON incident (statut, gravite, date_declaration);
CREATE INDEX IF NOT EXISTS idx_incident_bien ON incident (bien_id);
