-- ==============================================================================
-- ImmoGest — Base 2 : immogest_maintenance (PostgreSQL / Neon)
-- Périmètre : Microservice maintenance-service (E3)
-- Modules : F-15 à F-18 | Règle : RM-04
-- Note : bien_id et incident_id sont des références logiques (pas de FK inter-bases)
-- ==============================================================================

CREATE TABLE IF NOT EXISTS prestataire (
    id          BIGSERIAL PRIMARY KEY,
    nom         VARCHAR(150) NOT NULL,
    specialite  VARCHAR(100) NOT NULL,
    email       VARCHAR(150) NOT NULL,
    telephone   VARCHAR(30),
    actif       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS contrat_entretien (
    id              BIGSERIAL PRIMARY KEY,
    prestataire_id  BIGINT        NOT NULL REFERENCES prestataire(id),
    bien_id         BIGINT        NOT NULL,
    reference       VARCHAR(50)   NOT NULL UNIQUE,
    date_debut      DATE          NOT NULL,
    date_fin        DATE          NOT NULL,
    montant_annuel  NUMERIC(12,2) NOT NULL,
    statut          VARCHAR(30)   NOT NULL DEFAULT 'ACTIF',
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS ordre_intervention (
    id              BIGSERIAL PRIMARY KEY,
    bien_id         BIGINT        NOT NULL,
    incident_id     BIGINT,
    prestataire_id  BIGINT        REFERENCES prestataire(id),
    titre           VARCHAR(150)  NOT NULL,
    description     TEXT,
    statut          VARCHAR(40)   NOT NULL DEFAULT 'CREE', -- CREE, ATTENTE_DEVIS, ATTENTE_ACCORD_PROPRIO, EN_COURS, TERMINE
    cout_final      NUMERIC(12,2),
    date_creation   TIMESTAMP     NOT NULL DEFAULT NOW(),
    date_cloture    TIMESTAMP
);

CREATE TABLE IF NOT EXISTS devis (
    id                      BIGSERIAL PRIMARY KEY,
    ordre_intervention_id   BIGINT        NOT NULL REFERENCES ordre_intervention(id) ON DELETE CASCADE,
    prestataire_id          BIGINT        NOT NULL REFERENCES prestataire(id),
    montant                 NUMERIC(12,2) NOT NULL,
    est_concurrent          BOOLEAN       NOT NULL DEFAULT FALSE, -- RM-04 si > 5000 MAD
    valide_proprietaire     BOOLEAN       NOT NULL DEFAULT FALSE, -- RM-04 si > 5000 MAD
    statut                  VARCHAR(30)   NOT NULL DEFAULT 'SOUMIS', -- SOUMIS, ACCEPTE, REFUSE
    date_devis              TIMESTAMP     NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS alerte_diagnostic (
    id                  BIGSERIAL PRIMARY KEY,
    bien_id             BIGINT       NOT NULL,
    type_diagnostic     VARCHAR(80)  NOT NULL, -- DPE, GAZ, ELECTRICITE, AMIANTE...
    date_expiration     DATE         NOT NULL,
    bloquant_location   BOOLEAN      NOT NULL DEFAULT TRUE, -- RM-04
    alerte_envoyee      BOOLEAN      NOT NULL DEFAULT FALSE,
    updated_at          TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_maintenance_bien ON ordre_intervention (bien_id, statut);
CREATE INDEX IF NOT EXISTS idx_diag_bien_exp ON alerte_diagnostic (bien_id, date_expiration);
