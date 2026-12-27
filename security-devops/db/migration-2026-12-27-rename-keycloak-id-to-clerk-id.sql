-- Migration 0.68 (2026-12-27) : renommage utilisateur.keycloak_id -> clerk_id
-- La colonne stocke l'identifiant Clerk (sub du JWT), pas un identifiant Keycloak.
-- Idempotent : ne renomme que si keycloak_id existe et clerk_id n'existe pas.
-- Aucune donnee n'est supprimee ; en cas d'etat ambigu, la migration echoue
-- sans rien modifier (transaction annulee par l'outil d'application).
-- Application : .\scripts\neon-apply-sql.ps1 -SqlFile security-devops\db\migration-2026-12-27-rename-keycloak-id-to-clerk-id.sql
DO $$
DECLARE
    has_old boolean;
    has_new boolean;
BEGIN
    SELECT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'utilisateur' AND column_name = 'keycloak_id'
    ) INTO has_old;
    SELECT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_schema = 'public' AND table_name = 'utilisateur' AND column_name = 'clerk_id'
    ) INTO has_new;

    IF has_old AND NOT has_new THEN
        ALTER TABLE utilisateur RENAME COLUMN keycloak_id TO clerk_id;
        RAISE NOTICE 'utilisateur.keycloak_id renommee en clerk_id';
    ELSIF has_new AND NOT has_old THEN
        RAISE NOTICE 'utilisateur.clerk_id deja presente, rien a faire';
    ELSE
        RAISE EXCEPTION 'Etat ambigu pour utilisateur.keycloak_id/clerk_id (keycloak_id=%, clerk_id=%), migration annulee', has_old, has_new;
    END IF;

    IF EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'utilisateur_keycloak_id_key')
       AND NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'utilisateur_clerk_id_key') THEN
        ALTER TABLE utilisateur RENAME CONSTRAINT utilisateur_keycloak_id_key TO utilisateur_clerk_id_key;
    END IF;
END $$;
