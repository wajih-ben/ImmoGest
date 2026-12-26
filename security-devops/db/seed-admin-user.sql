-- Template : premier ADMIN (remplacer les placeholders, puis executer dans Neon / psql)
-- Preferer : .\scripts\bootstrap-admin.ps1 -Email ... -ApplySql

INSERT INTO agence (nom, ville, adresse, telephone, email)
SELECT 'ImmoGest Demo', 'Paris', '1 rue de la Demo', NULL, 'contact@immogest.demo'
WHERE NOT EXISTS (SELECT 1 FROM agence LIMIT 1);

-- clerk_user_id = id Clerk (ex. user_2abc...) ; login souvent = email
INSERT INTO utilisateur (
    keycloak_id, login, email, nom, prenom, telephone, role, actif, agence_id
)
VALUES (
    'user_REMPLACER',
    'admin@exemple.com',
    'admin@exemple.com',
    'ImmoGest',
    'Admin',
    NULL,
    'ADMIN',
    TRUE,
    (SELECT id FROM agence ORDER BY id LIMIT 1)
)
ON CONFLICT (email) DO UPDATE SET
    keycloak_id = EXCLUDED.keycloak_id,
    role = 'ADMIN',
    actif = TRUE;