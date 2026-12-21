-- ==============================================================================
-- ImmoGest — Base 4 : immogest_rent (PostgreSQL / Neon)
-- Périmètre : Microservice rent-service (E3)
-- Modules : F-22 à F-24 | Règles : RM-03 (SOAP Garantie loyers), RM-06
-- Note : bail_id, locataire_id, proprietaire_id, bien_id sont des IDs logiques
-- ==============================================================================

CREATE TABLE IF NOT EXISTS appel_loyer (
    id              BIGSERIAL PRIMARY KEY,
    bail_id         BIGINT        NOT NULL,
    locataire_id    BIGINT        NOT NULL,
    mois            INT           NOT NULL CHECK (mois BETWEEN 1 AND 12),
    annee           INT           NOT NULL,
    montant_loyer   NUMERIC(12,2) NOT NULL,
    montant_charges NUMERIC(12,2) NOT NULL DEFAULT 0,
    montant_total   NUMERIC(12,2) NOT NULL,
    date_echeance   DATE          NOT NULL,
    statut          VARCHAR(30)   NOT NULL DEFAULT 'EMIS', -- EMIS, PAYE, PARTIEL, IMPAYE
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW(),
    UNIQUE (bail_id, mois, annee)
);

CREATE TABLE IF NOT EXISTS paiement (
    id                  BIGSERIAL PRIMARY KEY,
    appel_loyer_id      BIGINT        NOT NULL REFERENCES appel_loyer(id),
    montant             NUMERIC(12,2) NOT NULL,
    mode_paiement       VARCHAR(30)   NOT NULL, -- ESPECES, CARTE, VIREMENT
    ref_transaction     VARCHAR(100),
    ref_quittance_pdf   VARCHAR(500),
    date_paiement       TIMESTAMP     NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS dossier_impaye (
    id                      BIGSERIAL PRIMARY KEY,
    appel_loyer_id          BIGINT        NOT NULL UNIQUE REFERENCES appel_loyer(id),
    bail_id                 BIGINT        NOT NULL,
    statut_garantie         VARCHAR(40)   NOT NULL DEFAULT 'EN_ATTENTE_GARANTIE', -- EN_ATTENTE_GARANTIE (RM-03), COUVERT, REFUSE, RECOUVREMENT (RM-06)
    montant_couvert         NUMERIC(12,2) NOT NULL DEFAULT 0,
    plafond_annuel_restant  NUMERIC(12,2),
    procedure_recouvrement  BOOLEAN       NOT NULL DEFAULT FALSE, -- RM-06 (> 2 mois impayés)
    nb_tentatives_soap      INT           NOT NULL DEFAULT 0,
    date_maj                TIMESTAMP     NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS reversement_proprietaire (
    id                  BIGSERIAL PRIMARY KEY,
    proprietaire_id     BIGINT        NOT NULL,
    bien_id             BIGINT        NOT NULL,
    mois                INT           NOT NULL,
    annee               INT           NOT NULL,
    montant_brut        NUMERIC(12,2) NOT NULL,
    honoraires_agence   NUMERIC(12,2) NOT NULL,
    montant_net         NUMERIC(12,2) NOT NULL,
    statut              VARCHAR(30)   NOT NULL DEFAULT 'PREPARE', -- PREPARE, VERSE
    date_reversement    DATE
);

CREATE INDEX IF NOT EXISTS idx_appel_loyer_bail ON appel_loyer (bail_id, annee, mois, statut);
CREATE INDEX IF NOT EXISTS idx_impaye_statut ON dossier_impaye (statut_garantie, bail_id);
