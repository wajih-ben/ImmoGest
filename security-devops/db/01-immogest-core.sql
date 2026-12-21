-- ==============================================================================
-- ImmoGest — Base 1 : immogest_core (PostgreSQL / Neon)
-- Périmètre : Cœur Jakarta EE (E1, E2, E4)
-- Modules : F-01 à F-14, F-28 à F-35 | Règles : RM-01, RM-02, RM-06, RM-07, RM-08
-- ==============================================================================

-- 1. Organisation & Utilisateurs (F-33, F-35)
CREATE TABLE IF NOT EXISTS agence (
    id          BIGSERIAL PRIMARY KEY,
    nom         VARCHAR(150) NOT NULL,
    ville       VARCHAR(100) NOT NULL,
    adresse     VARCHAR(255) NOT NULL,
    telephone   VARCHAR(30),
    email       VARCHAR(150),
    created_at  TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS utilisateur (
    id              BIGSERIAL PRIMARY KEY,
    keycloak_id     VARCHAR(100) UNIQUE,
    login           VARCHAR(100) NOT NULL UNIQUE,
    email           VARCHAR(150) NOT NULL UNIQUE,
    nom             VARCHAR(100) NOT NULL,
    prenom          VARCHAR(100) NOT NULL,
    telephone       VARCHAR(30),
    role            VARCHAR(30)  NOT NULL, -- ADMIN, GESTIONNAIRE, AGENT_VISITE, TECHNICIEN, PROPRIETAIRE, COMPTABLE, LOCATAIRE
    actif           BOOLEAN      NOT NULL DEFAULT TRUE,
    agence_id       BIGINT REFERENCES agence(id),
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS delegation_portefeuille (
    id                      BIGSERIAL PRIMARY KEY,
    gestionnaire_source_id  BIGINT NOT NULL REFERENCES utilisateur(id),
    gestionnaire_cible_id   BIGINT NOT NULL REFERENCES utilisateur(id),
    date_debut              DATE   NOT NULL,
    date_fin                DATE   NOT NULL,
    motif                   VARCHAR(255),
    active                  BOOLEAN NOT NULL DEFAULT TRUE,
    created_at              TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_delegation_duree CHECK (date_fin >= date_debut AND (date_fin - date_debut) <= 30)
);

-- 2. Propriétaires & Mandats (F-02)
CREATE TABLE IF NOT EXISTS proprietaire (
    id              BIGSERIAL PRIMARY KEY,
    utilisateur_id  BIGINT UNIQUE REFERENCES utilisateur(id),
    nom             VARCHAR(100) NOT NULL,
    prenom          VARCHAR(100) NOT NULL,
    email           VARCHAR(150) NOT NULL UNIQUE,
    telephone       VARCHAR(30),
    iban            VARCHAR(64),
    adresse         VARCHAR(255),
    created_at      TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS mandat_gestion (
    id              BIGSERIAL PRIMARY KEY,
    proprietaire_id BIGINT        NOT NULL REFERENCES proprietaire(id),
    reference       VARCHAR(50)   NOT NULL UNIQUE,
    taux_honoraires NUMERIC(5,2)  NOT NULL,
    date_debut      DATE          NOT NULL,
    date_fin        DATE          NOT NULL,
    statut          VARCHAR(30)   NOT NULL DEFAULT 'ACTIF',
    created_at      TIMESTAMP     NOT NULL DEFAULT NOW()
);

-- 3. Biens immobiliers & Héritage JPA (@Inheritance JOINED) (F-01, F-04, F-05, RM-07)
CREATE TABLE IF NOT EXISTS type_bien (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(50)  NOT NULL UNIQUE,
    libelle     VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS residence (
    id          BIGSERIAL PRIMARY KEY,
    nom         VARCHAR(150) NOT NULL,
    adresse     VARCHAR(255) NOT NULL,
    ville       VARCHAR(100) NOT NULL,
    quartier    VARCHAR(100)
);

CREATE TABLE IF NOT EXISTS bien (
    id                  BIGSERIAL PRIMARY KEY,
    reference           VARCHAR(50)    NOT NULL UNIQUE,
    type_discriminant   VARCHAR(30)    NOT NULL, -- APPARTEMENT, MAISON, LOCAL
    type_bien_id        BIGINT         REFERENCES type_bien(id),
    proprietaire_id     BIGINT         NOT NULL REFERENCES proprietaire(id),
    mandat_id           BIGINT         REFERENCES mandat_gestion(id),
    gestionnaire_id     BIGINT         NOT NULL REFERENCES utilisateur(id),
    residence_id        BIGINT         REFERENCES residence(id),
    -- Adresse (@Embeddable)
    rue                 VARCHAR(255)   NOT NULL,
    ville               VARCHAR(100)   NOT NULL,
    quartier            VARCHAR(100),
    code_postal         VARCHAR(20),
    -- Caractéristiques
    surface             NUMERIC(10,2)  NOT NULL,
    nb_pieces           INT            NOT NULL,
    loyer_base          NUMERIC(12,2)  NOT NULL,
    charges             NUMERIC(12,2)  NOT NULL DEFAULT 0,
    statut              VARCHAR(30)    NOT NULL DEFAULT 'DISPONIBLE', -- DISPONIBLE, RESERVE, LOUE, ARCHIVE
    version             INT            NOT NULL DEFAULT 0, -- Verrouillage optimiste (RM-07)
    created_at          TIMESTAMP      NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS appartement (
    id              BIGINT PRIMARY KEY REFERENCES bien(id) ON DELETE CASCADE,
    etage           INT,
    ascenseur       BOOLEAN NOT NULL DEFAULT FALSE,
    balcon          BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS maison (
    id              BIGINT PRIMARY KEY REFERENCES bien(id) ON DELETE CASCADE,
    surface_jardin  NUMERIC(10,2),
    garage          BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS local_commercial (
    id              BIGINT PRIMARY KEY REFERENCES bien(id) ON DELETE CASCADE,
    activite_autorisee VARCHAR(150),
    vitrine         BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE IF NOT EXISTS document_bien (
    id              BIGSERIAL PRIMARY KEY,
    bien_id         BIGINT       NOT NULL REFERENCES bien(id) ON DELETE CASCADE,
    categorie       VARCHAR(40)  NOT NULL, -- DIAGNOSTIC, PHOTO, BAIL_SIGNE
    nom_original    VARCHAR(255) NOT NULL,
    chemin_stockage VARCHAR(500) NOT NULL, -- Hors racine web (F-04 / S-15)
    type_mime       VARCHAR(100) NOT NULL,
    taille_octets   BIGINT       NOT NULL,
    date_expiration DATE,                  -- Utilisé pour RM-04 (diagnostics)
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- 4. Visites & Candidatures (F-06 à F-10, RM-01, RM-02, RM-06)
CREATE TABLE IF NOT EXISTS candidat (
    id              BIGSERIAL PRIMARY KEY,
    utilisateur_id  BIGINT UNIQUE REFERENCES utilisateur(id),
    nom             VARCHAR(100) NOT NULL,
    prenom          VARCHAR(100) NOT NULL,
    email           VARCHAR(150) NOT NULL,
    telephone       VARCHAR(30),
    situation_pro   VARCHAR(100),
    bloque_impayes  BOOLEAN      NOT NULL DEFAULT FALSE, -- RM-06 (> 2 mois impayés)
    created_at      TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS visite (
    id              BIGSERIAL PRIMARY KEY,
    bien_id         BIGINT    NOT NULL REFERENCES bien(id),
    agent_id        BIGINT    NOT NULL REFERENCES utilisateur(id),
    candidat_id     BIGINT    NOT NULL REFERENCES candidat(id),
    date_debut      TIMESTAMP NOT NULL,
    date_fin        TIMESTAMP NOT NULL,
    statut          VARCHAR(30) NOT NULL DEFAULT 'PLANIFIEE',
    compte_rendu    TEXT,
    rappel_envoye   BOOLEAN   NOT NULL DEFAULT FALSE, -- F-10 (J-1)
    created_at      TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS candidature (
    id                      BIGSERIAL PRIMARY KEY,
    bien_id                 BIGINT        NOT NULL REFERENCES bien(id),
    candidat_id             BIGINT        NOT NULL REFERENCES candidat(id),
    revenus_foyer           NUMERIC(12,2) NOT NULL,
    a_garant                BOOLEAN       NOT NULL DEFAULT FALSE,
    nom_garant              VARCHAR(150),
    revenus_garant          NUMERIC(12,2),
    statut                  VARCHAR(40)   NOT NULL DEFAULT 'BROUILLON', -- BROUILLON, SOUMISE, BLOQUEE_SOLVABILITE, FORCEE, LISTE_ATTENTE, RETENUE, EXPIREE, ACCEPTEE, REFUSEE
    rang_attente            INT,
    justification_forcage   TEXT,                                       -- RM-02
    date_proposition        TIMESTAMP,
    date_limite_signature   TIMESTAMP,                                  -- RM-01 (72h / 48h)
    version                 INT           NOT NULL DEFAULT 0,
    created_at              TIMESTAMP     NOT NULL DEFAULT NOW()
);

-- 5. Baux & États des lieux (F-11 à F-14, RM-06, RM-07)
CREATE TABLE IF NOT EXISTS bail (
    id                  BIGSERIAL PRIMARY KEY,
    reference           VARCHAR(50)   NOT NULL UNIQUE,
    bien_id             BIGINT        NOT NULL REFERENCES bien(id),
    locataire_id        BIGINT        NOT NULL REFERENCES candidat(id),
    candidature_id      BIGINT        UNIQUE REFERENCES candidature(id),
    date_debut          DATE          NOT NULL,
    date_fin            DATE          NOT NULL,
    loyer_mensuel       NUMERIC(12,2) NOT NULL,
    charges_mensuelles  NUMERIC(12,2) NOT NULL DEFAULT 0,
    depot_garantie      NUMERIC(12,2) NOT NULL,
    derniere_revision   DATE,                                      -- RM-06 (max 1 fois/an)
    indice_revision     NUMERIC(6,3),
    statut              VARCHAR(30)   NOT NULL DEFAULT 'ACTIF',    -- EN_ATTENTE_SIGNATURE, ACTIF, RESILIE
    chemin_pdf          VARCHAR(500),
    version             INT           NOT NULL DEFAULT 0,          -- RM-06 / RM-07
    created_at          TIMESTAMP     NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS etat_des_lieux (
    id              BIGSERIAL PRIMARY KEY,
    bail_id         BIGINT      NOT NULL REFERENCES bail(id),
    type_edl        VARCHAR(20) NOT NULL, -- ENTREE, SORTIE
    date_edl        DATE        NOT NULL,
    observations    TEXT,
    chemin_pdf      VARCHAR(500),
    created_at      TIMESTAMP   NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS ligne_etat_lieux (
    id                  BIGSERIAL PRIMARY KEY,
    etat_des_lieux_id   BIGINT       NOT NULL REFERENCES etat_des_lieux(id) ON DELETE CASCADE,
    piece               VARCHAR(100) NOT NULL,
    element             VARCHAR(100) NOT NULL,
    etat                VARCHAR(30)  NOT NULL, -- NEUF, BON, USAGE, DEGRADE
    commentaire         TEXT
);

-- 6. Messagerie temps réel (F-28, F-29)
CREATE TABLE IF NOT EXISTS message_residence (
    id              BIGSERIAL PRIMARY KEY,
    residence_id    BIGINT       NOT NULL REFERENCES residence(id),
    auteur_id       BIGINT       NOT NULL REFERENCES utilisateur(id),
    titre           VARCHAR(150) NOT NULL,
    contenu         TEXT         NOT NULL,
    date_envoi      TIMESTAMP    NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS accuse_lecture (
    id                      BIGSERIAL PRIMARY KEY,
    message_residence_id    BIGINT    NOT NULL REFERENCES message_residence(id) ON DELETE CASCADE,
    utilisateur_id          BIGINT    NOT NULL REFERENCES utilisateur(id),
    date_lecture            TIMESTAMP NOT NULL DEFAULT NOW(),
    UNIQUE (message_residence_id, utilisateur_id)
);

CREATE TABLE IF NOT EXISTS message_chat (
    id              BIGSERIAL PRIMARY KEY,
    bail_id         BIGINT    NOT NULL REFERENCES bail(id),
    expediteur_id   BIGINT    NOT NULL REFERENCES utilisateur(id),
    contenu         TEXT      NOT NULL,
    lu              BOOLEAN   NOT NULL DEFAULT FALSE,
    date_envoi      TIMESTAMP NOT NULL DEFAULT NOW()
);

-- 7. Journal d'audit en insertion seule (F-34, RM-08)
CREATE TABLE IF NOT EXISTS journal_audit (
    id                  BIGSERIAL PRIMARY KEY,
    utilisateur_login   VARCHAR(100) NOT NULL,
    action              VARCHAR(50)  NOT NULL, -- LECTURE, CREATION, MODIFICATION, ACCES_REFUSE, DELEGATION
    entite              VARCHAR(100) NOT NULL, -- CANDIDATURE, BAIL, BIEN, etc.
    entite_id           BIGINT,
    details             TEXT,
    adresse_ip          VARCHAR(64)  NOT NULL,
    date_action         TIMESTAMP    NOT NULL DEFAULT NOW()
);

-- Protection RM-08 : interdiction de modifier ou supprimer le journal d'audit
CREATE OR REPLACE FUNCTION fn_prevent_audit_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'RM-08 : Le journal d''audit est en insertion seule et ne peut pas etre modifie ou supprime.';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_journal_audit_no_update ON journal_audit;
CREATE TRIGGER trg_journal_audit_no_update
    BEFORE UPDATE OR DELETE ON journal_audit
    FOR EACH ROW EXECUTE FUNCTION fn_prevent_audit_mutation();

-- Index de recherche multicritère (F-05) et performance
CREATE INDEX IF NOT EXISTS idx_bien_recherche ON bien (ville, quartier, type_discriminant, statut, loyer_base, surface);
CREATE INDEX IF NOT EXISTS idx_bien_gestionnaire ON bien (gestionnaire_id);
CREATE INDEX IF NOT EXISTS idx_visite_agent_date ON visite (agent_id, date_debut, date_fin);
CREATE INDEX IF NOT EXISTS idx_candidature_statut_limite ON candidature (statut, date_limite_signature);
CREATE INDEX IF NOT EXISTS idx_audit_date_entite ON journal_audit (date_action, entite, utilisateur_login);
