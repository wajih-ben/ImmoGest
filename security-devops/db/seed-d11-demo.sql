-- ==============================================================================
-- ImmoGest - Seeder D-11 (Jeu de donnees de demonstration)
-- Exigence PDF D-11 : 100 biens, 30 proprietaires, 80 locataires, 5 employes, 1 compte par role
-- Idempotent : peut etre re-execute sans creer de doublons ni ecraser les donnees existantes.
-- Donnees fictives identifiees (clerk_id seed_*, emails *@immogest.ma, references IMMO-/MND-/BAIL-2026-*).
-- Les comptes sont des lignes locales uniquement : aucun compte Clerk n'est cree ici
-- (les 1 compte par role connectables sont les comptes de test Clerk de la phase 0).
-- Application : .\scripts\neon-apply-sql.ps1 -SqlFile security-devops\db\seed-d11-demo.sql
-- ==============================================================================

BEGIN;

-- 1. Agence par defaut
INSERT INTO agence (nom, ville, adresse, telephone, email)
SELECT 'ImmoGest Maroc', 'Casablanca', '45 Boulevard d''Anfa', '+212522001122', 'contact@immogest.ma'
WHERE NOT EXISTS (SELECT 1 FROM agence);

-- 2. Types de biens & Residences
INSERT INTO type_bien (code, libelle) VALUES
    ('APPARTEMENT', 'Appartement'),
    ('MAISON', 'Maison / Villa'),
    ('LOCAL', 'Local commercial')
ON CONFLICT (code) DO NOTHING;

INSERT INTO residence (nom, adresse, ville, quartier)
SELECT v.nom, v.adresse, v.ville, v.quartier
FROM (VALUES
    ('Residence Les Palmiers', '12 Rue des Orangers', 'Casablanca', 'Maarif'),
    ('Residence Al Majd', '88 Avenue Mohammed VI', 'Rabat', 'Agdal'),
    ('Residence Atlas', '19 Boulevard Guéliz', 'Marrakech', 'Gueliz'),
    ('Residence Detroit', '5 Avenue d''Espagne', 'Tanger', 'Malabata'),
    ('Residence Saiss', '33 Avenue Hassan II', 'Fes', 'Ville Nouvelle')
) AS v(nom, adresse, ville, quartier)
WHERE NOT EXISTS (SELECT 1 FROM residence r WHERE r.nom = v.nom);

-- 3. Comptes staff (1 ADMIN demo si absent + 5 employes couvrant les roles)
INSERT INTO utilisateur (clerk_id, login, email, nom, prenom, telephone, role, actif, agence_id)
VALUES
    ('seed_admin_demo', 'admin.demo@immogest.ma', 'admin.demo@immogest.ma', 'Alami', 'Karim', '+212600000001', 'ADMIN', TRUE, (SELECT id FROM agence ORDER BY id LIMIT 1)),
    ('seed_gest_1', 'gestionnaire1@immogest.ma', 'gestionnaire1@immogest.ma', 'Bennani', 'Salma', '+212600000002', 'GESTIONNAIRE', TRUE, (SELECT id FROM agence ORDER BY id LIMIT 1)),
    ('seed_gest_2', 'gestionnaire2@immogest.ma', 'gestionnaire2@immogest.ma', 'Tazi', 'Youssef', '+212600000003', 'GESTIONNAIRE', TRUE, (SELECT id FROM agence ORDER BY id LIMIT 1)),
    ('seed_agent_1', 'agent.visite@immogest.ma', 'agent.visite@immogest.ma', 'Idrissi', 'Nadia', '+212600000004', 'AGENT_VISITE', TRUE, (SELECT id FROM agence ORDER BY id LIMIT 1)),
    ('seed_tech_1', 'technicien@immogest.ma', 'technicien@immogest.ma', 'Chraibi', 'Omar', '+212600000005', 'TECHNICIEN', TRUE, (SELECT id FROM agence ORDER BY id LIMIT 1)),
    ('seed_compta_1', 'comptable@immogest.ma', 'comptable@immogest.ma', 'Fassi', 'Houda', '+212600000006', 'COMPTABLE', TRUE, (SELECT id FROM agence ORDER BY id LIMIT 1))
ON CONFLICT (email) DO NOTHING;

-- 4. 30 Proprietaires + 30 comptes utilisateur PROPRIETAIRE + 30 Mandats de gestion
DO $$
DECLARE
    v_agence_id BIGINT;
    v_user_id BIGINT;
    v_prop_id BIGINT;
    v_email TEXT;
    i INT;
BEGIN
    SELECT id INTO v_agence_id FROM agence ORDER BY id LIMIT 1;

    FOR i IN 1..30 LOOP
        v_email := format('proprietaire%s@immogest.ma', i);

        INSERT INTO utilisateur (clerk_id, login, email, nom, prenom, telephone, role, actif, agence_id)
        VALUES (
            format('seed_prop_%s', i),
            v_email,
            v_email,
            format('Benali_%s', i),
            CASE WHEN i % 2 = 0 THEN 'Rachid' ELSE 'Latifa' END,
            format('+21261000%s', lpad(i::text, 4, '0')),
            'PROPRIETAIRE',
            TRUE,
            v_agence_id
        )
        ON CONFLICT (email) DO NOTHING;

        SELECT id INTO v_user_id FROM utilisateur WHERE email = v_email;

        INSERT INTO proprietaire (utilisateur_id, nom, prenom, email, telephone, iban, adresse)
        VALUES (
            v_user_id,
            format('Benali_%s', i),
            CASE WHEN i % 2 = 0 THEN 'Rachid' ELSE 'Latifa' END,
            v_email,
            format('+21261000%s', lpad(i::text, 4, '0')),
            format('MA64011519000001205000%s', lpad(i::text, 6, '0')),
            format('%s Avenue Hassan II, Casablanca', 10 + i)
        )
        ON CONFLICT (email) DO NOTHING;

        SELECT id INTO v_prop_id FROM proprietaire WHERE email = v_email;

        INSERT INTO mandat_gestion (proprietaire_id, reference, taux_honoraires, date_debut, date_fin, statut)
        VALUES (
            v_prop_id,
            format('MND-2026-%s', lpad(i::text, 3, '0')),
            7.00 + (i % 4),
            DATE '2026-01-01',
            DATE '2028-12-31',
            'ACTIF'
        )
        ON CONFLICT (reference) DO NOTHING;
    END LOOP;
END $$;

-- 5. 80 Locataires / Candidats + 80 comptes utilisateur LOCATAIRE
DO $$
DECLARE
    v_agence_id BIGINT;
    v_user_id BIGINT;
    v_email TEXT;
    i INT;
BEGIN
    SELECT id INTO v_agence_id FROM agence ORDER BY id LIMIT 1;

    FOR i IN 1..80 LOOP
        v_email := format('locataire%s@immogest.ma', i);

        INSERT INTO utilisateur (clerk_id, login, email, nom, prenom, telephone, role, actif, agence_id)
        VALUES (
            format('seed_loc_%s', i),
            v_email,
            v_email,
            format('ElKhoury_%s', i),
            CASE WHEN i % 2 = 0 THEN 'Yasmine' ELSE 'Mehdi' END,
            format('+21262000%s', lpad(i::text, 4, '0')),
            'LOCATAIRE',
            TRUE,
            v_agence_id
        )
        ON CONFLICT (email) DO NOTHING;

        SELECT id INTO v_user_id FROM utilisateur WHERE email = v_email;

        IF NOT EXISTS (SELECT 1 FROM candidat WHERE email = v_email) THEN
            INSERT INTO candidat (utilisateur_id, nom, prenom, email, telephone, situation_pro, bloque_impayes)
            VALUES (
                v_user_id,
                format('ElKhoury_%s', i),
                CASE WHEN i % 2 = 0 THEN 'Yasmine' ELSE 'Mehdi' END,
                v_email,
                format('+21262000%s', lpad(i::text, 4, '0')),
                CASE (i % 3)
                    WHEN 0 THEN 'CDI Ingenieur'
                    WHEN 1 THEN 'Fonctionnaire'
                    ELSE 'Profession liberale'
                END,
                FALSE
            );
        END IF;
    END LOOP;
END $$;

-- 6. 100 Biens (60 Appartements, 25 Maisons, 15 Locaux) + photos seed + diagnostics
DO $$
DECLARE
    v_prop_ids BIGINT[];
    v_mandat_ids BIGINT[];
    v_gest_ids BIGINT[];
    v_res_ids BIGINT[];
    v_type_app BIGINT;
    v_type_mai BIGINT;
    v_type_loc BIGINT;
    v_bien_id BIGINT;
    v_ref TEXT;
    v_disc TEXT;
    v_type_id BIGINT;
    v_ville TEXT;
    v_quartier TEXT;
    v_statut TEXT;
    v_img TEXT;
    v_img_size BIGINT;
    i INT;
BEGIN
    -- Perimetre strictement limite aux lignes de demonstration : sur une base
    -- contenant deja des donnees de l'equipe, les biens seed ne doivent jamais
    -- etre rattaches a un proprietaire/mandat/gestionnaire/residence reels,
    -- et proprietaire i reste aligne avec son mandat MND-2026-i.
    SELECT array_agg(id ORDER BY substring(email FROM 'proprietaire([0-9]+)@')::int) INTO v_prop_ids FROM proprietaire WHERE email LIKE 'proprietaire%@immogest.ma';
    SELECT array_agg(id ORDER BY reference) INTO v_mandat_ids FROM mandat_gestion WHERE reference LIKE 'MND-2026-%';
    SELECT array_agg(id ORDER BY clerk_id) INTO v_gest_ids FROM utilisateur WHERE clerk_id LIKE 'seed_gest_%';
    SELECT array_agg(id ORDER BY nom) INTO v_res_ids FROM residence WHERE nom IN ('Residence Les Palmiers', 'Residence Al Majd', 'Residence Atlas', 'Residence Detroit', 'Residence Saiss');
    SELECT id INTO v_type_app FROM type_bien WHERE code = 'APPARTEMENT';
    SELECT id INTO v_type_mai FROM type_bien WHERE code = 'MAISON';
    SELECT id INTO v_type_loc FROM type_bien WHERE code = 'LOCAL';

    FOR i IN 1..100 LOOP
        v_ref := format('IMMO-%s', lpad(i::text, 3, '0'));

        IF i <= 60 THEN
            v_disc := 'APPARTEMENT';
            v_type_id := v_type_app;
            IF i % 2 = 0 THEN
                v_img := 'seed/appartement-1.jpg';
                v_img_size := 663588;
            ELSE
                v_img := 'seed/appartement-2.jpg';
                v_img_size := 854200;
            END IF;
        ELSIF i <= 85 THEN
            v_disc := 'MAISON';
            v_type_id := v_type_mai;
            IF i % 2 = 0 THEN
                v_img := 'seed/maison-1.jpg';
                v_img_size := 828088;
            ELSE
                v_img := 'seed/maison-2.jpg';
                v_img_size := 951770;
            END IF;
        ELSE
            v_disc := 'LOCAL';
            v_type_id := v_type_loc;
            IF i % 2 = 0 THEN
                v_img := 'seed/local-1.jpg';
                v_img_size := 735159;
            ELSE
                v_img := 'seed/local-2.jpg';
                v_img_size := 716616;
            END IF;
        END IF;

        CASE (i % 5)
            WHEN 0 THEN v_ville := 'Casablanca'; v_quartier := 'Maarif';
            WHEN 1 THEN v_ville := 'Rabat'; v_quartier := 'Agdal';
            WHEN 2 THEN v_ville := 'Marrakech'; v_quartier := 'Gueliz';
            WHEN 3 THEN v_ville := 'Tanger'; v_quartier := 'Malabata';
            ELSE v_ville := 'Fes'; v_quartier := 'Ville Nouvelle';
        END CASE;

        IF i <= 25 THEN
            v_statut := 'LOUE';
        ELSIF i <= 35 THEN
            v_statut := 'RESERVE';
        ELSE
            v_statut := 'DISPONIBLE';
        END IF;

        IF NOT EXISTS (SELECT 1 FROM bien WHERE reference = v_ref) THEN
            INSERT INTO bien (
                reference, type_discriminant, type_bien_id, proprietaire_id, mandat_id,
                gestionnaire_id, residence_id, rue, ville, quartier, code_postal,
                surface, nb_pieces, loyer_base, charges, statut, version
            ) VALUES (
                v_ref,
                v_disc,
                v_type_id,
                v_prop_ids[1 + ((i - 1) % array_length(v_prop_ids, 1))],
                v_mandat_ids[1 + ((i - 1) % array_length(v_mandat_ids, 1))],
                v_gest_ids[1 + ((i - 1) % array_length(v_gest_ids, 1))],
                CASE WHEN v_disc = 'APPARTEMENT' THEN v_res_ids[1 + ((i - 1) % array_length(v_res_ids, 1))] ELSE NULL END,
                format('%s Rue Al Massira', i * 3),
                v_ville,
                v_quartier,
                format('%s000', 20 + (i % 5) * 10),
                CASE v_disc
                    WHEN 'APPARTEMENT' THEN 65 + (i % 6) * 15
                    WHEN 'MAISON' THEN 160 + (i % 5) * 30
                    ELSE 80 + (i % 4) * 25
                END,
                CASE v_disc
                    WHEN 'APPARTEMENT' THEN 2 + (i % 3)
                    WHEN 'MAISON' THEN 5 + (i % 3)
                    ELSE 2 + (i % 2)
                END,
                CASE v_disc
                    WHEN 'APPARTEMENT' THEN 4200 + (i % 8) * 500
                    WHEN 'MAISON' THEN 9500 + (i % 6) * 1000
                    ELSE 6500 + (i % 5) * 900
                END,
                CASE v_disc
                    WHEN 'APPARTEMENT' THEN 350
                    WHEN 'MAISON' THEN 500
                    ELSE 450
                END,
                v_statut,
                0
            )
            RETURNING id INTO v_bien_id;

            IF v_disc = 'APPARTEMENT' THEN
                INSERT INTO appartement (id, etage, ascenseur, balcon)
                VALUES (v_bien_id, 1 + (i % 7), (i % 2 = 0), TRUE);
            ELSIF v_disc = 'MAISON' THEN
                INSERT INTO maison (id, surface_jardin, garage)
                VALUES (v_bien_id, 40 + (i % 5) * 20, TRUE);
            ELSE
                INSERT INTO local_commercial (id, activite_autorisee, vitrine)
                VALUES (v_bien_id, 'Commerce et Bureaux', TRUE);
            END IF;

            INSERT INTO document_bien (bien_id, categorie, nom_original, chemin_stockage, type_mime, taille_octets, date_expiration)
            VALUES
                (v_bien_id, 'PHOTO', replace(v_img, 'seed/', ''), v_img, 'image/jpeg', v_img_size, NULL),
                (v_bien_id, 'DIAGNOSTIC', format('diagnostic-dpe-%s.pdf', v_ref), format('seed/diagnostic-dpe-%s.pdf', v_ref), 'application/pdf', 124500, DATE '2028-06-30');
        END IF;
    END LOOP;
END $$;

-- 7. 25 Baux actifs pour les 25 premiers biens (statut LOUE)
DO $$
DECLARE
    v_bien RECORD;
    v_cand_ids BIGINT[];
    v_cand_id BIGINT;
    v_cand_idx INT := 1;
    v_bail_ref TEXT;
BEGIN
    -- Meme perimetre demo : candidats seed et biens seed uniquement.
    SELECT array_agg(id ORDER BY substring(email FROM 'locataire([0-9]+)@')::int) INTO v_cand_ids FROM candidat WHERE email LIKE 'locataire%@immogest.ma';

    FOR v_bien IN SELECT id, loyer_base, charges FROM bien WHERE statut = 'LOUE' AND reference LIKE 'IMMO-%' ORDER BY reference LIMIT 25 LOOP
        v_bail_ref := format('BAIL-2026-%s', lpad(v_cand_idx::text, 3, '0'));
        v_cand_id := v_cand_ids[1 + ((v_cand_idx - 1) % array_length(v_cand_ids, 1))];

        IF NOT EXISTS (SELECT 1 FROM bail WHERE reference = v_bail_ref) THEN
            INSERT INTO bail (
                reference, bien_id, locataire_id, candidature_id,
                date_debut, date_fin, loyer_mensuel, charges_mensuelles,
                depot_garantie, statut, version
            ) VALUES (
                v_bail_ref,
                v_bien.id,
                v_cand_id,
                NULL,
                DATE '2026-01-01',
                DATE '2027-12-31',
                v_bien.loyer_base,
                v_bien.charges,
                v_bien.loyer_base * 2,
                'ACTIF',
                0
            );
        END IF;
        v_cand_idx := v_cand_idx + 1;
    END LOOP;
END $$;

-- 8. Controle D-11 (comptes du perimetre demonstration uniquement)
SELECT 'biens_seed' AS controle, count(*) AS n FROM bien WHERE reference LIKE 'IMMO-%'
UNION ALL SELECT 'proprietaires_seed', count(*) FROM proprietaire WHERE email LIKE 'proprietaire%@immogest.ma'
UNION ALL SELECT 'locataires_seed', count(*) FROM candidat WHERE email LIKE 'locataire%@immogest.ma'
UNION ALL SELECT 'employes_seed', count(*) FROM utilisateur WHERE clerk_id IN ('seed_gest_1', 'seed_gest_2', 'seed_agent_1', 'seed_tech_1', 'seed_compta_1')
UNION ALL SELECT 'roles_couverts_seed', count(DISTINCT role) FROM utilisateur WHERE clerk_id LIKE 'seed\_%';

COMMIT;
