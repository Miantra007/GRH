-- =====================================================================
-- ACHAT : données nécessaires au test du processus d'achat complet.
--
-- Ordre d'exécution (base GRH déjà en place : role, responsable, departement...) :
--   psql -h localhost -U postgres -d grh -f db/achat/00_reset_achat.sql
--   psql -h localhost -U postgres -d grh -f db/achat/schema_achat_final_postgresql.sql
--   psql -h localhost -U postgres -d grh -f db/achat/donnees_achat_final.sql
--
-- Le script peut être relancé : il n'insère pas de doublon.
-- Mot de passe de TOUS les comptes : motdepasse123
-- =====================================================================
BEGIN;

-- ---------------------------------------------------------------------
-- 1. Comptes utilisés par le processus achat
--    (les comptes GRH existants ne sont pas modifiés, seuls les manquants sont créés)
-- ---------------------------------------------------------------------
INSERT INTO role (libelle)
SELECT v.libelle FROM (VALUES ('Manager'), ('Directeur'), ('Financier'), ('Direction générale'),
                              ('Fournisseur'), ('Magasinier')) AS v(libelle)
WHERE NOT EXISTS (SELECT 1 FROM role r WHERE r.libelle = v.libelle);

INSERT INTO responsable (id_role, id_statut_employe, email, mot_de_passe, date_embauche)
SELECT (SELECT id_role FROM role WHERE libelle = v.role ORDER BY id_role LIMIT 1),
       (SELECT id_statut_employe FROM statut_employe WHERE libelle = 'ACTIF'),
       v.email, '$2b$12$AL9SLkK5ftyES4VMS/kY7u6HFPsSRN5kwJzOlR/H7jOfXsr0ylsWG', DATE '2024-01-02'
FROM (VALUES
    ('magasinier@entreprise.mg',            'Magasinier'),
    ('directeur.achat@entreprise.mg',       'Directeur'),
    ('directeur.marketing@entreprise.mg',   'Directeur'),
    ('directeur.production@entreprise.mg',  'Directeur'),
    ('directeur.finance@entreprise.mg',     'Directeur'),
    ('manager.marketing@entreprise.mg',     'Manager'),
    ('manager.production@entreprise.mg',    'Manager'),
    ('manager.finance@entreprise.mg',       'Manager'),
    ('finance@entreprise.mg',               'Financier'),
    ('dg@entreprise.mg',                    'Direction générale'),
    ('fournisseur1@entreprise.mg',          'Fournisseur'),
    ('fournisseur2@entreprise.mg',          'Fournisseur'),
    ('fournisseur3@entreprise.mg',          'Fournisseur'),
    ('fournisseur4@entreprise.mg',          'Fournisseur')
) AS v(email, role)
WHERE NOT EXISTS (SELECT 1 FROM responsable r WHERE r.email = v.email);

-- Départements : responsable (crée les DA) et directeur (valide les DA).
-- La base GRH (grh_schema.sql) n'a pas de directeur de département : colonne ajoutée si elle manque.
ALTER TABLE departement ADD COLUMN IF NOT EXISTS id_directeur INTEGER REFERENCES responsable(id_responsable);

INSERT INTO departement (nom_dept, id_responsable, id_directeur)
SELECT v.nom, (SELECT id_responsable FROM responsable WHERE email = v.resp),
       (SELECT id_responsable FROM responsable WHERE email = v.dir)
FROM (VALUES
    ('Achat',      'directeur.achat@entreprise.mg',    'directeur.achat@entreprise.mg'),
    ('Marketing',  'manager.marketing@entreprise.mg',  'directeur.marketing@entreprise.mg'),
    ('Production', 'manager.production@entreprise.mg', 'directeur.production@entreprise.mg'),
    ('Finance',    'manager.finance@entreprise.mg',    'directeur.finance@entreprise.mg')
) AS v(nom, resp, dir)
WHERE NOT EXISTS (SELECT 1 FROM departement d WHERE lower(d.nom_dept) = lower(v.nom));

-- Départements déjà créés par la base GRH : on complète seulement ce qui manque (responsable, directeur).
UPDATE departement d
SET id_responsable = COALESCE(d.id_responsable, (SELECT id_responsable FROM responsable WHERE email = v.resp)),
    id_directeur   = COALESCE(d.id_directeur,   (SELECT id_responsable FROM responsable WHERE email = v.dir))
FROM (VALUES
    ('Achat',      'directeur.achat@entreprise.mg',    'directeur.achat@entreprise.mg'),
    ('Marketing',  'manager.marketing@entreprise.mg',  'directeur.marketing@entreprise.mg'),
    ('Production', 'manager.production@entreprise.mg', 'directeur.production@entreprise.mg'),
    ('Finance',    'manager.finance@entreprise.mg',    'directeur.finance@entreprise.mg')
) AS v(nom, resp, dir)
WHERE lower(d.nom_dept) = lower(v.nom);

-- ---------------------------------------------------------------------
-- 2. Articles
-- ---------------------------------------------------------------------
INSERT INTO article (code, designation, description, unite) VALUES
    ('ART-CHAISE',  'Chaise de bureau',        'Chaise ergonomique à roulettes',     'piece'),
    ('ART-SOURIS',  'Souris optique USB',      'Souris filaire 3 boutons',           'piece'),
    ('ART-CLAVIER', 'Clavier AZERTY USB',      'Clavier filaire AZERTY',             'piece'),
    ('ART-ECRAN',   'Écran 24 pouces',         'Moniteur LED Full HD 24"',           'piece'),
    ('ART-PAPIER',  'Ramette papier A4',       'Ramette 500 feuilles 80 g',          'ramette'),
    ('ART-TONER',   'Cartouche toner laser',   'Toner noir pour imprimante laser',   'piece'),
    ('ART-BUREAU',  'Bureau 140 cm',           'Bureau droit 140 x 70 cm',           'piece')
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------
-- 3. Centres de coût et budgets de l'année
-- ---------------------------------------------------------------------
INSERT INTO centre_cout (code, libelle, id_dept)
SELECT v.code, v.libelle, d.id_dept
FROM (VALUES
    ('CC-ACH', 'Fonctionnement Achat',      'Achat'),
    ('CC-MKT', 'Fonctionnement Marketing',  'Marketing'),
    ('CC-PRD', 'Fonctionnement Production', 'Production'),
    ('CC-FIN', 'Fonctionnement Finance',    'Finance')
) AS v(code, libelle, dept)
JOIN departement d ON lower(d.nom_dept) = lower(v.dept)
ON CONFLICT (code) DO NOTHING;

INSERT INTO budget (id_centre_cout, annee, montant_alloue)
SELECT c.id_centre_cout, EXTRACT(YEAR FROM CURRENT_DATE)::INT, v.montant
FROM (VALUES ('CC-ACH', 20000000), ('CC-MKT', 30000000), ('CC-PRD', 50000000), ('CC-FIN', 15000000)) AS v(code, montant)
JOIN centre_cout c ON c.code = v.code
ON CONFLICT (id_centre_cout, annee) DO NOTHING;

-- ---------------------------------------------------------------------
-- 4. Stock initial (inventaire) : mouvements AJUSTEMENT, signe +1, DISPONIBLE
--    Exemple du guide : 6 chaises en stock pour une demande de 15.
-- ---------------------------------------------------------------------
INSERT INTO mouvement_stock (id_article, id_type_mouvement, quantite, id_signe, id_statut_stock,
                             id_responsable, reference_type, reference_id, commentaire)
SELECT a.id_article,
       (SELECT id_type_mouvement FROM ref_mouvement_stock_type_mouvement WHERE code = 'AJUSTEMENT'),
       v.qte,
       (SELECT id_signe FROM ref_mouvement_stock_signe WHERE code = '1'),
       (SELECT id_statut_stock FROM ref_mouvement_stock_statut_stock WHERE code = 'DISPONIBLE'),
       (SELECT id_responsable FROM responsable WHERE email = 'magasinier@entreprise.mg'),
       'INVENTAIRE', NULL, 'Inventaire initial'
FROM (VALUES ('ART-CHAISE', 6), ('ART-PAPIER', 40), ('ART-CLAVIER', 3), ('ART-TONER', 2)) AS v(code, qte)
JOIN article a ON a.code = v.code
WHERE NOT EXISTS (SELECT 1 FROM mouvement_stock m WHERE m.id_article = a.id_article AND m.reference_type = 'INVENTAIRE');

-- ---------------------------------------------------------------------
-- 5. Libellés français des tables de référence
--    Le schéma initialise libelle = code (ex. MAUVAISE_QUALITE) : le backend
--    utilise toujours le code, ces libellés ne servent qu'à l'affichage.
-- ---------------------------------------------------------------------
UPDATE ref_analyse_comparative_statut t SET libelle = v.libelle FROM (VALUES ('BROUILLON', 'Brouillon'), ('VALIDEE', 'Validée (transmise à la DG)'), ('ANNULEE', 'Annulée')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_bon_commande_statut t SET libelle = v.libelle FROM (VALUES ('BROUILLON', 'Brouillon'), ('ENVOYE', 'Envoyé au fournisseur'), ('CONFIRME', 'Confirmé'), ('PARTIELLEMENT_LIVRE', 'Partiellement livré'), ('LIVRE', 'Livré'), ('ANNULE', 'Annulé')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_bon_reception_statut t SET libelle = v.libelle FROM (VALUES ('BROUILLON', 'Brouillon'), ('VALIDE', 'Validé'), ('ANNULE', 'Annulé')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_bon_retour_ligne_motif t SET libelle = v.libelle FROM (VALUES ('MAUVAIS_PRODUIT', 'Mauvais produit'), ('MAUVAISE_QUALITE', 'Mauvaise qualité / défaut'), ('QUANTITE', 'Erreur de quantité'), ('DETERIORATION', 'Détérioration'), ('SURPLUS_REFUSE', 'Surplus refusé'), ('AUTRE', 'Autre')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_bon_retour_statut t SET libelle = v.libelle FROM (VALUES ('BROUILLON', 'Brouillon'), ('VALIDE', 'Autorisé'), ('REMIS_FOURNISSEUR', 'Remis au fournisseur'), ('ANNULE', 'Annulé')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_confirmation_commande_decision t SET libelle = v.libelle FROM (VALUES ('CONFIRMEE', 'Confirmée'), ('REFUSEE', 'Refusée'), ('MODIFICATION_DEMANDEE', 'Modification demandée')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_consultation_fournisseur_statut t SET libelle = v.libelle FROM (VALUES ('INVITE', 'Invité'), ('A_REPONDU', 'A répondu'), ('SANS_REPONSE', 'Sans réponse'), ('REFUSE', 'A décliné'), ('SELECTIONNE', 'Sélectionné'), ('NON_RETENU', 'Non retenu')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_consultation_statut t SET libelle = v.libelle FROM (VALUES ('EN_COURS', 'En cours'), ('TERMINEE', 'Terminée'), ('ANNULEE', 'Annulée')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_decision_achat_decision t SET libelle = v.libelle FROM (VALUES ('FOURNISSEUR_RETENU', 'Fournisseur retenu'), ('RECONSULTATION', 'Nouvelle consultation'), ('REJET', 'Rejet de l’achat')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_demande_achat_priorite t SET libelle = v.libelle FROM (VALUES ('BASSE', 'Basse'), ('NORMALE', 'Normale'), ('HAUTE', 'Haute'), ('URGENTE', 'Urgente')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_demande_achat_statut t SET libelle = v.libelle FROM (VALUES ('BROUILLON', 'Brouillon'), ('SOUMISE', 'Soumise'), ('A_CORRIGER', 'À corriger'), ('APPROUVEE', 'Approuvée'), ('REJETEE', 'Rejetée'), ('EN_TRAITEMENT_ACHAT', 'En traitement achat'), ('CLOTUREE', 'Clôturée'), ('ANNULEE', 'Annulée')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_facture_fournisseur_statut_controle t SET libelle = v.libelle FROM (VALUES ('A_CONTROLER', 'À contrôler'), ('CONFORME', 'Conforme'), ('BLOQUEE', 'Bloquée'), ('EXCEPTION', 'Acceptée en exception'), ('ANNULEE', 'Annulée')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_mouvement_stock_signe t SET libelle = v.libelle FROM (VALUES ('-1', 'Sortie'), ('1', 'Entrée')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_mouvement_stock_statut_stock t SET libelle = v.libelle FROM (VALUES ('DISPONIBLE', 'Disponible'), ('QUARANTAINE', 'Quarantaine')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_mouvement_stock_type_mouvement t SET libelle = v.libelle FROM (VALUES ('ENTREE_RECEPTION', 'Entrée réception'), ('SORTIE_DEPARTEMENT', 'Sortie vers département'), ('SORTIE_RETOUR', 'Sortie retour fournisseur'), ('ENTREE_RETOUR', 'Retour du département'), ('AJUSTEMENT', 'Ajustement d’inventaire'), ('MISE_EN_QUARANTAINE', 'Mise en quarantaine'), ('SORTIE_QUARANTAINE', 'Sortie de quarantaine')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_paiement_mode_paiement t SET libelle = v.libelle FROM (VALUES ('VIREMENT', 'Virement'), ('CHEQUE', 'Chèque'), ('ESPECES', 'Espèces'), ('MOBILE_MONEY', 'Mobile money'), ('AUTRE', 'Autre')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_reclamation_solution_demandee t SET libelle = v.libelle FROM (VALUES ('REMPLACEMENT', 'Remplacement'), ('REPARATION', 'Réparation'), ('AVOIR', 'Avoir'), ('REMBOURSEMENT', 'Remboursement'), ('AUTRE', 'Autre')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_reclamation_statut t SET libelle = v.libelle FROM (VALUES ('BROUILLON', 'Brouillon'), ('ENVOYEE', 'Envoyée'), ('EN_ATTENTE_REPONSE', 'En attente de réponse'), ('ACCEPTEE', 'Acceptée'), ('REFUSEE', 'Refusée'), ('REMPLACEMENT_EN_ATTENTE', 'Remplacement en attente'), ('RESOLUE', 'Résolue'), ('ANNULEE', 'Annulée')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_reclamation_type_reclamation t SET libelle = v.libelle FROM (VALUES ('DETERIORATION', 'Détérioration'), ('MAUVAISE_QUALITE', 'Mauvaise qualité'), ('NON_CONFORMITE', 'Non-conformité'), ('QUANTITE_MANQUANTE', 'Quantité manquante'), ('DEFAUT_FONCTIONNEMENT', 'Défaut de fonctionnement'), ('AUTRE', 'Autre')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_reponse_reclamation_solution_proposee t SET libelle = v.libelle FROM (VALUES ('REMPLACEMENT', 'Remplacement accepté'), ('REPARATION', 'Réparation proposée'), ('AVOIR', 'Avoir accepté'), ('REMBOURSEMENT', 'Remboursement'), ('REFUS', 'Réclamation refusée (justifiée)'), ('AUTRE', 'Autre solution à négocier')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_reponse_reclamation_statut_decision t SET libelle = v.libelle FROM (VALUES ('PROPOSEE', 'Proposée'), ('ACCEPTEE', 'Acceptée'), ('REFUSEE', 'Contestée')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_resultat_comparaison_statut_seuils t SET libelle = v.libelle FROM (VALUES ('DANS_LES_SEUILS', 'Dans les seuils'), ('DEPASSEMENT', 'Dépassement de seuil')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_seuil_critere_unite t SET libelle = v.libelle FROM (VALUES ('POURCENT', 'Pourcentage'), ('JOUR', 'Jours')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_surplus_reception_statut t SET libelle = v.libelle FROM (VALUES ('EN_ATTENTE', 'En attente'), ('ACCEPTE', 'Accepté'), ('REFUSE', 'Refusé')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE ref_validation_da_decision t SET libelle = v.libelle FROM (VALUES ('APPROUVEE', 'Approuvée'), ('REJETEE', 'Rejetée'), ('A_CORRIGER', 'À corriger')) AS v(code, libelle) WHERE t.code = v.code;
UPDATE critere_comparaison c SET libelle = v.libelle FROM (VALUES ('PRIX', 'Prix (montant total)'), ('LIVRAISON', 'Délai de livraison'), ('PAIEMENT', 'Délai de paiement')) AS v(code, libelle) WHERE c.code = v.code;

COMMIT;

-- Contrôle rapide
SELECT r.libelle AS role, p.email FROM responsable p JOIN role r ON r.id_role = p.id_role
WHERE r.libelle IN ('Manager','Directeur','Financier','Direction générale','Fournisseur','Magasinier')
ORDER BY r.libelle, p.email;
