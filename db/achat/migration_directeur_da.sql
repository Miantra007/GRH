-- =====================================================================
-- ACHAT : alignement des modules 1 à 4 sur Guide.md
--
-- Exécution (APRÈS grh_schema.sql puis achat_schema.sql) :
--     psql -U postgres -d grh -f db/achat/migration_directeur_da.sql
--
-- Ce que ce script met en place :
--   1. Le département a un DIRECTEUR, distinct de son RESPONSABLE.
--      Le responsable émet la demande, le directeur la valide.
--   2. Un département porte la fonction achat (est_service_achat).
--      Son directeur reçoit toutes les DA et pilote le stock (module 2).
--   3. demande_achat.id_directeur : le directeur qui valide la DA.
--      La validation vaut pour TOUTES les DA (MP et HMP), et plus
--      seulement pour les HMP comme le faisait l'ancien CHECK.
--   4. mouvement_stock.id_dept_destination : vers quel département part
--      le stock dispatché. Traçabilité seule, le stock reste global.
--   5. Le FOURNISSEUR devient un rôle connecté : il dépose lui-même son
--      pro-forma (module 2) et consulte ses bons de commande (module 4).
-- =====================================================================
\c grh

-- ---------------------------------------------------------------------
-- 0. RÔLES
-- ---------------------------------------------------------------------
INSERT INTO role (libelle)
SELECT t.v
FROM (VALUES ('Directeur'), ('Fournisseur')) AS t(v)
WHERE NOT EXISTS (SELECT 1 FROM role r WHERE r.libelle = t.v);

-- ---------------------------------------------------------------------
-- 1. DÉPARTEMENT : directeur + marqueur du service achat
-- ---------------------------------------------------------------------
ALTER TABLE departement
    ADD COLUMN IF NOT EXISTS id_directeur      INTEGER REFERENCES responsable(id_responsable),
    ADD COLUMN IF NOT EXISTS est_service_achat BOOLEAN NOT NULL DEFAULT FALSE;

-- Le directeur d'un département n'est pas son responsable : sinon le
-- demandeur validerait sa propre demande.
ALTER TABLE departement DROP CONSTRAINT IF EXISTS dept_directeur_distinct;
ALTER TABLE departement ADD CONSTRAINT dept_directeur_distinct
    CHECK (id_directeur IS NULL OR id_responsable IS NULL OR id_directeur <> id_responsable);

-- Un seul département porte la fonction achat.
DROP INDEX IF EXISTS ux_departement_service_achat;
CREATE UNIQUE INDEX ux_departement_service_achat
    ON departement ((est_service_achat)) WHERE est_service_achat;

-- ---------------------------------------------------------------------
-- 2. DEMANDE D'ACHAT : validation par le directeur du département
-- ---------------------------------------------------------------------
ALTER TABLE demande_achat
    ADD COLUMN IF NOT EXISTS id_directeur              INTEGER REFERENCES responsable(id_responsable),
    ADD COLUMN IF NOT EXISTS date_validation_directeur TIMESTAMP;

-- L'ancien CHECK n'exigeait la validation hiérarchique que pour les HMP
-- (id_type_demande = 1 est MP). Il bloquerait désormais la soumission
-- d'une DA HMP, puisque id_valideur_hierarchique n'est plus alimenté.
-- Il est anonyme : on le retrouve par sa définition, pas par un nom deviné.
DO $$
DECLARE nom_contrainte text;
BEGIN
    FOR nom_contrainte IN
        SELECT conname FROM pg_constraint
        WHERE conrelid = 'demande_achat'::regclass
          AND contype = 'c'
          AND pg_get_constraintdef(oid) LIKE '%id_valideur_hierarchique%'
          AND pg_get_constraintdef(oid) LIKE '%id_type_demande%'
    LOOP
        EXECUTE format('ALTER TABLE demande_achat DROP CONSTRAINT %I', nom_contrainte);
        RAISE NOTICE 'Contrainte HMP supprimée : %', nom_contrainte;
    END LOOP;
END $$;

-- Reprise des DA déjà sorties du brouillon : l'ancien valideur fait foi,
-- à défaut le directeur du département demandeur.
UPDATE demande_achat da
SET id_directeur = COALESCE(da.id_valideur_hierarchique, d.id_directeur),
    date_validation_directeur = COALESCE(da.date_validation_hierarchique, da.date_soumission, now())
FROM departement d
WHERE d.id_dept = da.id_dept
  AND da.id_statut_da <> 1          -- 1 = BROUILLON
  AND da.id_directeur IS NULL;

-- NOT VALID : les éventuelles DA historiques incomplètes sont tolérées,
-- mais toute insertion ou mise à jour est contrôlée.
-- Sur une base reconstruite depuis les scripts, VALIDATE passe sans erreur :
--     ALTER TABLE demande_achat VALIDATE CONSTRAINT da_directeur_requis;
ALTER TABLE demande_achat DROP CONSTRAINT IF EXISTS da_directeur_requis;
ALTER TABLE demande_achat ADD CONSTRAINT da_directeur_requis
    CHECK (id_statut_da = 1 OR id_directeur IS NOT NULL) NOT VALID;

ALTER TABLE demande_achat DROP CONSTRAINT IF EXISTS da_directeur_distinct;
ALTER TABLE demande_achat ADD CONSTRAINT da_directeur_distinct
    CHECK (id_directeur IS NULL OR id_directeur <> id_createur);

ALTER TABLE demande_achat DROP CONSTRAINT IF EXISTS da_directeur_date;
ALTER TABLE demande_achat ADD CONSTRAINT da_directeur_date
    CHECK ((id_directeur IS NULL) = (date_validation_directeur IS NULL));

COMMENT ON COLUMN demande_achat.id_valideur_hierarchique IS
    'Colonne héritée. La validation fait foi dans id_directeur depuis migration_directeur_da.sql.';

-- ---------------------------------------------------------------------
-- 3. DISPATCH : département destinataire du stock (module 2)
-- ---------------------------------------------------------------------
ALTER TABLE mouvement_stock
    ADD COLUMN IF NOT EXISTS id_dept_destination INTEGER REFERENCES departement(id_dept);

-- Seul un dispatch (type 2 = SORTIE_DISPATCH) porte un département destinataire.
ALTER TABLE mouvement_stock DROP CONSTRAINT IF EXISTS mouvement_dest_dispatch;
ALTER TABLE mouvement_stock ADD CONSTRAINT mouvement_dest_dispatch
    CHECK (id_dept_destination IS NULL OR id_type_mouvement = 2) NOT VALID;

COMMENT ON COLUMN mouvement_stock.id_dept_destination IS
    'Département vers lequel le stock est dispatché. Traçabilité : le stock disponible reste global.';

-- ---------------------------------------------------------------------
-- 4. FOURNISSEUR CONNECTÉ
-- ---------------------------------------------------------------------
-- Compte de connexion du fournisseur, dans la table responsable comme
-- tous les autres acteurs (rôle « Fournisseur »).
ALTER TABLE fournisseur
    ADD COLUMN IF NOT EXISTS id_responsable INTEGER REFERENCES responsable(id_responsable);

DROP INDEX IF EXISTS ux_fournisseur_responsable;
CREATE UNIQUE INDEX ux_fournisseur_responsable
    ON fournisseur (id_responsable) WHERE id_responsable IS NOT NULL;

-- Un pro-forma est soit saisi par l'acheteur (cas d'origine), soit déposé
-- par le fournisseur lui-même. Exactement une des deux origines.
ALTER TABLE proforma ALTER COLUMN id_acheteur DROP NOT NULL;
ALTER TABLE proforma
    ADD COLUMN IF NOT EXISTS id_fournisseur_saisie INTEGER REFERENCES responsable(id_responsable);

ALTER TABLE proforma DROP CONSTRAINT IF EXISTS proforma_origine;
ALTER TABLE proforma ADD CONSTRAINT proforma_origine
    CHECK ((id_acheteur IS NOT NULL) <> (id_fournisseur_saisie IS NOT NULL)) NOT VALID;

COMMENT ON COLUMN proforma.id_fournisseur_saisie IS
    'Compte fournisseur ayant déposé le pro-forma lui-même. Exclusif avec id_acheteur.';

-- ---------------------------------------------------------------------
-- 5. DONNÉES : départements, directeurs, comptes fournisseurs
--    Mot de passe de tous les comptes créés ici : motdepasse123
-- ---------------------------------------------------------------------
-- Les trois départements de Guide.md (Informatique, Finance, Achat).
INSERT INTO departement (nom_dept)
SELECT t.v
FROM (VALUES ('Informatique'), ('Finance'), ('Achat')) AS t(v)
WHERE NOT EXISTS (SELECT 1 FROM departement d WHERE d.nom_dept = t.v);

-- Un responsable (émetteur) et un directeur (valideur) par département.
INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = t.role ORDER BY id_role LIMIT 1),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       t.email, '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG', DATE '2021-01-01'
FROM (VALUES
    ('resp.informatique@entreprise.mg',      'Demandeur'),
    ('directeur.informatique@entreprise.mg', 'Directeur'),
    ('resp.finance@entreprise.mg',           'Demandeur'),
    ('directeur.finance@entreprise.mg',      'Directeur'),
    ('resp.achat@entreprise.mg',             'Demandeur'),
    ('directeur.achat@entreprise.mg',        'Directeur')
) AS t(email, role)
WHERE NOT EXISTS (SELECT 1 FROM responsable r WHERE r.email = t.email);

-- COALESCE : un département qui existait déjà (le « Finance » du module RH, par exemple)
-- garde son responsable. On ne fait que combler ce qui manque.
UPDATE departement d
SET id_responsable = COALESCE(d.id_responsable, (SELECT id_responsable FROM responsable WHERE email = t.resp)),
    id_directeur   = COALESCE(d.id_directeur,   (SELECT id_responsable FROM responsable WHERE email = t.dir))
FROM (VALUES
    ('Informatique', 'resp.informatique@entreprise.mg', 'directeur.informatique@entreprise.mg'),
    ('Finance',      'resp.finance@entreprise.mg',      'directeur.finance@entreprise.mg'),
    ('Achat',        'resp.achat@entreprise.mg',        'directeur.achat@entreprise.mg')
) AS t(dept, resp, dir)
WHERE d.nom_dept = t.dept;

-- Le département Achat porte la fonction achat : son directeur reçoit
-- toutes les DA, consulte le stock et dispatche.
UPDATE departement SET est_service_achat = FALSE WHERE est_service_achat;
UPDATE departement SET est_service_achat = TRUE  WHERE nom_dept = 'Achat';

-- Un centre de coût par département, pour que la DA soit saisissable.
INSERT INTO centre_cout (code, libelle, id_dept)
SELECT t.code, t.libelle, d.id_dept
FROM (VALUES
    ('CC-INFO',    'Informatique', 'Informatique'),
    ('CC-FINANCE', 'Finance',      'Finance'),
    ('CC-ACHAT',   'Achat',        'Achat')
) AS t(code, libelle, dept)
JOIN departement d ON d.nom_dept = t.dept
ON CONFLICT (code) DO NOTHING;

-- Articles. Sans article, le formulaire de DA du module 1 ne peut pas être rempli.
-- Mêmes codes que db/achat/achat_donnees_test.sql : son merge reste sans effet.
INSERT INTO article (code, designation, id_type_demande, id_unite, actif)
SELECT t.code, t.designation, td.id_type_demande, u.id_unite, TRUE
FROM (VALUES
    ('SUCRE-BLANC', 'Sucre blanc', 'MP',  'T'),
    ('SOURIS-USB',  'Souris USB',  'HMP', 'PCE'),
    ('CLAVIER-USB', 'Clavier USB', 'HMP', 'PCE')
) AS t(code, designation, type, unite)
JOIN type_demande td ON td.libelle = t.type
JOIN unite_mesure u  ON u.code = t.unite
ON CONFLICT (code) DO NOTHING;

-- Comptes de connexion des fournisseurs. Le module 2 exige au moins
-- 3 offres : trois fournisseurs, donc trois comptes.
INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = 'Fournisseur' ORDER BY id_role LIMIT 1),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       t.email, '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG', DATE '2021-01-01'
FROM (VALUES ('contact@f1.mg'), ('contact@f2.mg'), ('contact@f3.mg')) AS t(email)
WHERE NOT EXISTS (SELECT 1 FROM responsable r WHERE r.email = t.email);

-- Les fournisseurs eux-mêmes, si achat_donnees_test.sql n'a pas été joué.
INSERT INTO fournisseur (nom, email, telephone, adresse, nif, actif)
SELECT t.nom, t.email, t.telephone, 'Antananarivo', t.nif, TRUE
FROM (VALUES
    ('Fournisseur F1', 'contact@f1.mg', '+261 34 00 000 01', 'NIF-F1'),
    ('Fournisseur F2', 'contact@f2.mg', '+261 34 00 000 02', 'NIF-F2'),
    ('Fournisseur F3', 'contact@f3.mg', '+261 34 00 000 03', 'NIF-F3')
) AS t(nom, email, telephone, nif)
WHERE NOT EXISTS (SELECT 1 FROM fournisseur f WHERE f.nom = t.nom);

-- Rattachement fournisseur -> compte, par email.
UPDATE fournisseur f
SET id_responsable = r.id_responsable
FROM responsable r
WHERE r.email = f.email
  AND f.id_responsable IS NULL
  AND r.id_role = (SELECT id_role FROM role WHERE libelle = 'Fournisseur' ORDER BY id_role LIMIT 1);
