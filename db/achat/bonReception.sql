-- =====================================================================
-- BON DE RÉCEPTION : préparation des acteurs (département Achat, directeur
-- achat, fournisseur).
-- Exécution (APRÈS grh_schema.sql et achat_schema.sql) :
--   psql -U postgres -f bonReception.sql
-- Script ré-exécutable : chaque étape vérifie si elle a déjà été faite.
-- Mot de passe des comptes créés : motdepasse123 (haché en BCrypt).
-- =====================================================================
\c grh

-- ---------------------------------------------------------------------
-- 1. Colonne id_directeur dans departement
-- ---------------------------------------------------------------------
ALTER TABLE departement
    ADD COLUMN IF NOT EXISTS id_directeur INTEGER REFERENCES responsable(id_responsable);

-- ---------------------------------------------------------------------
-- 2. Rôle « Fournisseur » + fournisseurs 1 à 4 (comptes dans responsable)
-- ---------------------------------------------------------------------
INSERT INTO role (libelle)
SELECT 'Fournisseur'
WHERE NOT EXISTS (SELECT 1 FROM role WHERE libelle = 'Fournisseur');

-- L'ancien compte unique « fournisseur@ » devient le fournisseur 1
UPDATE responsable
SET email = 'fournisseur1@entreprise.mg'
WHERE email = 'fournisseur@entreprise.mg'
  AND NOT EXISTS (SELECT 1 FROM responsable WHERE email = 'fournisseur1@entreprise.mg');

INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = 'Fournisseur'),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       t.email,
       '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG',
       CURRENT_DATE
FROM (VALUES ('fournisseur1@entreprise.mg'), ('fournisseur2@entreprise.mg'),
             ('fournisseur3@entreprise.mg'), ('fournisseur4@entreprise.mg')) AS t(email)
WHERE NOT EXISTS (SELECT 1 FROM responsable r WHERE r.email = t.email);

-- ---------------------------------------------------------------------
-- 3. Directeur achat dans responsable (rôle « Directeur »)
-- ---------------------------------------------------------------------
INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = 'Directeur'),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       'directeur.achat@entreprise.mg',
       '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG',
       DATE '2016-01-04'
WHERE NOT EXISTS (SELECT 1 FROM responsable WHERE email = 'directeur.achat@entreprise.mg');

-- ---------------------------------------------------------------------
-- 4. Département Achat : le responsable ET le directeur sont le directeur achat
-- ---------------------------------------------------------------------
INSERT INTO departement (nom_dept, id_responsable, id_directeur)
SELECT 'Achat', r.id_responsable, r.id_responsable
FROM responsable r
WHERE r.email = 'directeur.achat@entreprise.mg'
  AND NOT EXISTS (SELECT 1 FROM departement WHERE nom_dept = 'Achat');

-- Si le département existait déjà : on le rattache au directeur achat
UPDATE departement d
SET id_responsable = r.id_responsable,
    id_directeur   = r.id_responsable
FROM responsable r
WHERE r.email = 'directeur.achat@entreprise.mg'
  AND d.nom_dept = 'Achat';

-- ---------------------------------------------------------------------
-- 5. Directeurs des autres départements
--    Finance    -> directeur.finance (existe déjà)
--    Marketing  -> directeur.marketing (créé ici)
--    Production -> directeur.production (créé ici)
-- ---------------------------------------------------------------------
INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = 'Directeur'),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       t.email,
       '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG',
       t.date_embauche
FROM (VALUES ('directeur.marketing@entreprise.mg',  DATE '2015-06-01'),
             ('directeur.production@entreprise.mg', DATE '2013-02-11')) AS t(email, date_embauche)
WHERE NOT EXISTS (SELECT 1 FROM responsable r WHERE r.email = t.email);

UPDATE departement d
SET id_directeur = r.id_responsable
FROM (VALUES ('Finance',    'directeur.finance@entreprise.mg'),
             ('Marketing',  'directeur.marketing@entreprise.mg'),
             ('Production', 'directeur.production@entreprise.mg')) AS t(nom_dept, email)
JOIN responsable r ON r.email = t.email
WHERE d.nom_dept = t.nom_dept;


DELETE FROM role WHERE id IN (6, 7, 8, 9);
