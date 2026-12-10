-- =====================================================================
-- ACHAT : données de test pour les modules 1 et 2
-- À exécuter après db/taloha/grh_schema.sql puis db/achat/achat_schema.sql
-- psql -U grh -d grh -f db/achat/achat_donnees_test.sql
-- Comptes créés : mot de passe commun = motdepasse123
-- Le script peut être relancé sans dupliquer ses données.
-- =====================================================================
\c grh
BEGIN;

-- Rôles utiles au module Achat (normalement déjà ajoutés par achat_schema.sql).
INSERT INTO role (libelle)
SELECT v.libelle FROM (VALUES ('Manager'), ('Financier'), ('Demandeur'), ('Acheteur'), ('Magasinier')) AS v(libelle)
WHERE NOT EXISTS (SELECT 1 FROM role r WHERE r.libelle = v.libelle);

INSERT INTO statut_employe (libelle) VALUES ('ACTIF') ON CONFLICT (libelle) DO NOTHING;

-- Hash BCrypt de « motdepasse123 ».
-- Chef : valide les DA HMP du département Informatique.
INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = 'Manager' ORDER BY id_role LIMIT 1),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       'chef.informatique@entreprise.mg', '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG', DATE '2020-01-01'
WHERE NOT EXISTS (SELECT 1 FROM responsable WHERE email = 'chef.informatique@entreprise.mg');

INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = 'Demandeur' ORDER BY id_role LIMIT 1),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       'demandeur.informatique@entreprise.mg', '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG', DATE '2022-01-01'
WHERE NOT EXISTS (SELECT 1 FROM responsable WHERE email = 'demandeur.informatique@entreprise.mg');

INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = 'Acheteur' ORDER BY id_role LIMIT 1),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       'acheteur@entreprise.mg', '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG', DATE '2021-01-01'
WHERE NOT EXISTS (SELECT 1 FROM responsable WHERE email = 'acheteur@entreprise.mg');

INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = 'Magasinier' ORDER BY id_role LIMIT 1),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       'magasinier@entreprise.mg', '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG', DATE '2021-01-01'
WHERE NOT EXISTS (SELECT 1 FROM responsable WHERE email = 'magasinier@entreprise.mg');

INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = 'Financier' ORDER BY id_role LIMIT 1),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       'finance.achat@entreprise.mg', '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG', DATE '2021-01-01'
WHERE NOT EXISTS (SELECT 1 FROM responsable WHERE email = 'finance.achat@entreprise.mg');

-- Département HMP et son chef hiérarchique.
INSERT INTO departement (nom_dept, id_responsable)
SELECT 'Informatique', r.id_responsable
FROM responsable r
WHERE r.email = 'chef.informatique@entreprise.mg'
  AND NOT EXISTS (SELECT 1 FROM departement d WHERE d.nom_dept = 'Informatique');

UPDATE departement
SET id_responsable = (SELECT id_responsable FROM responsable WHERE email = 'chef.informatique@entreprise.mg')
WHERE nom_dept = 'Informatique';

INSERT INTO centre_cout (code, libelle, id_dept)
SELECT 'CC-INFO', 'Informatique', d.id_dept FROM departement d
WHERE d.nom_dept = 'Informatique'
ON CONFLICT (code) DO NOTHING;

INSERT INTO centre_cout (code, libelle, id_dept)
SELECT 'CC-PROD', 'Production', d.id_dept FROM departement d
WHERE d.nom_dept = 'Production'
ON CONFLICT (code) DO NOTHING;

-- Articles utilisés dans les exemples MP et HMP.
INSERT INTO article (code, designation, id_type_demande, id_unite, actif)
SELECT 'SUCRE-BLANC', 'Sucre blanc', td.id_type_demande, u.id_unite, TRUE
FROM type_demande td CROSS JOIN unite_mesure u
WHERE td.libelle = 'MP' AND u.code = 'T'
ON CONFLICT (code) DO NOTHING;

INSERT INTO article (code, designation, id_type_demande, id_unite, actif)
SELECT 'SOURIS-USB', 'Souris USB', td.id_type_demande, u.id_unite, TRUE
FROM type_demande td CROSS JOIN unite_mesure u
WHERE td.libelle = 'HMP' AND u.code = 'PCE'
ON CONFLICT (code) DO NOTHING;

INSERT INTO article (code, designation, id_type_demande, id_unite, actif)
SELECT 'CLAVIER-USB', 'Clavier USB', td.id_type_demande, u.id_unite, TRUE
FROM type_demande td CROSS JOIN unite_mesure u
WHERE td.libelle = 'HMP' AND u.code = 'PCE'
ON CONFLICT (code) DO NOTHING;

-- Trois fournisseurs minimum pour tester la comparaison des pro-formas.
INSERT INTO fournisseur (nom, email, telephone, adresse, nif, actif)
SELECT v.nom, v.email, v.telephone, v.adresse, v.nif, TRUE
FROM (VALUES
    ('Fournisseur F1', 'contact@f1.mg', '+261 34 00 000 01', 'Antananarivo', 'NIF-F1'),
    ('Fournisseur F2', 'contact@f2.mg', '+261 34 00 000 02', 'Antananarivo', 'NIF-F2'),
    ('Fournisseur F3', 'contact@f3.mg', '+261 34 00 000 03', 'Antananarivo', 'NIF-F3')
) AS v(nom, email, telephone, adresse, nif)
WHERE NOT EXISTS (SELECT 1 FROM fournisseur f WHERE f.nom = v.nom);

-- Stock initial : 1,5 tonne de sucre (insuffisant pour une DA de 5 T)
-- et 50 souris (suffisant pour une DA de 10 pièces).
INSERT INTO mouvement_stock (id_article, id_type_mouvement, id_statut_stock, quantite, id_responsable, date_mouvement, commentaire)
SELECT a.id_article,
       (SELECT id_type_mouvement FROM type_mouvement WHERE libelle = 'AJUSTEMENT'),
       (SELECT id_statut_stock FROM statut_stock WHERE libelle = 'DISPONIBLE'),
       1.500,
       (SELECT id_responsable FROM responsable WHERE email = 'magasinier@entreprise.mg'),
       CURRENT_TIMESTAMP,
       'Stock initial de démonstration : sucre blanc'
FROM article a WHERE a.code = 'SUCRE-BLANC'
  AND NOT EXISTS (SELECT 1 FROM mouvement_stock m WHERE m.commentaire = 'Stock initial de démonstration : sucre blanc');

INSERT INTO mouvement_stock (id_article, id_type_mouvement, id_statut_stock, quantite, id_responsable, date_mouvement, commentaire)
SELECT a.id_article,
       (SELECT id_type_mouvement FROM type_mouvement WHERE libelle = 'AJUSTEMENT'),
       (SELECT id_statut_stock FROM statut_stock WHERE libelle = 'DISPONIBLE'),
       50.000,
       (SELECT id_responsable FROM responsable WHERE email = 'magasinier@entreprise.mg'),
       CURRENT_TIMESTAMP,
       'Stock initial de démonstration : souris USB'
FROM article a WHERE a.code = 'SOURIS-USB'
  AND NOT EXISTS (SELECT 1 FROM mouvement_stock m WHERE m.commentaire = 'Stock initial de démonstration : souris USB');

COMMIT;
