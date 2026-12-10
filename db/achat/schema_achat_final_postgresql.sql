

-- Les colonnes de reference n'ont volontairement pas de DEFAULT : le backend
-- doit fournir l'identifiant correspondant a la valeur choisie dans la table de reference.
-- Role supplementaire recommande pour les receptions et mouvements physiques.
INSERT INTO role (libelle)
SELECT 'Magasinier'
WHERE NOT EXISTS (SELECT 1 FROM role WHERE libelle = 'Magasinier');

-- ---------------------------------------------------------------------------
-- TABLES DE REFERENCE : toutes les listes fermees sont normalisees.
-- Les tables metier stockent uniquement des identifiants (cles etrangeres).
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS ref_demande_achat_priorite (
    id_priorite BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_demande_achat_priorite(code, libelle) VALUES
    ('BASSE', 'BASSE'),
    ('NORMALE', 'NORMALE'),
    ('HAUTE', 'HAUTE'),
    ('URGENTE', 'URGENTE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_demande_achat_statut (
    id_statut BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_demande_achat_statut(code, libelle) VALUES
    ('BROUILLON', 'BROUILLON'),
    ('SOUMISE', 'SOUMISE'),
    ('A_CORRIGER', 'A_CORRIGER'),
    ('APPROUVEE', 'APPROUVEE'),
    ('REJETEE', 'REJETEE'),
    ('EN_TRAITEMENT_ACHAT', 'EN_TRAITEMENT_ACHAT'),
    ('CLOTUREE', 'CLOTUREE'),
    ('ANNULEE', 'ANNULEE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_validation_da_decision (
    id_decision BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_validation_da_decision(code, libelle) VALUES
    ('APPROUVEE', 'APPROUVEE'),
    ('REJETEE', 'REJETEE'),
    ('A_CORRIGER', 'A_CORRIGER')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_mouvement_stock_type_mouvement (
    id_type_mouvement BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_mouvement_stock_type_mouvement(code, libelle) VALUES
    ('ENTREE_RECEPTION', 'ENTREE_RECEPTION'),
    ('SORTIE_DEPARTEMENT', 'SORTIE_DEPARTEMENT'),
    ('SORTIE_RETOUR', 'SORTIE_RETOUR'),
    ('ENTREE_RETOUR', 'ENTREE_RETOUR'),
    ('AJUSTEMENT', 'AJUSTEMENT'),
    ('MISE_EN_QUARANTAINE', 'MISE_EN_QUARANTAINE'),
    ('SORTIE_QUARANTAINE', 'SORTIE_QUARANTAINE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_mouvement_stock_signe (
    id_signe BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_mouvement_stock_signe(code, libelle) VALUES
    ('-1', '-1'),
    ('1', '1')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_mouvement_stock_statut_stock (
    id_statut_stock BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_mouvement_stock_statut_stock(code, libelle) VALUES
    ('DISPONIBLE', 'DISPONIBLE'),
    ('QUARANTAINE', 'QUARANTAINE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_consultation_statut (
    id_statut BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_consultation_statut(code, libelle) VALUES
    ('EN_COURS', 'EN_COURS'),
    ('TERMINEE', 'TERMINEE'),
    ('ANNULEE', 'ANNULEE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_consultation_fournisseur_statut (
    id_statut BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_consultation_fournisseur_statut(code, libelle) VALUES
    ('INVITE', 'INVITE'),
    ('A_REPONDU', 'A_REPONDU'),
    ('SANS_REPONSE', 'SANS_REPONSE'),
    ('REFUSE', 'REFUSE'),
    ('SELECTIONNE', 'SELECTIONNE'),
    ('NON_RETENU', 'NON_RETENU')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_seuil_critere_unite (
    id_unite BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_seuil_critere_unite(code, libelle) VALUES
    ('POURCENT', 'POURCENT'),
    ('JOUR', 'JOUR')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_analyse_comparative_statut (
    id_statut BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_analyse_comparative_statut(code, libelle) VALUES
    ('BROUILLON', 'BROUILLON'),
    ('VALIDEE', 'VALIDEE'),
    ('ANNULEE', 'ANNULEE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_resultat_comparaison_statut_seuils (
    id_statut_seuils BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_resultat_comparaison_statut_seuils(code, libelle) VALUES
    ('DANS_LES_SEUILS', 'DANS_LES_SEUILS'),
    ('DEPASSEMENT', 'DEPASSEMENT')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_decision_achat_decision (
    id_decision BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_decision_achat_decision(code, libelle) VALUES
    ('FOURNISSEUR_RETENU', 'FOURNISSEUR_RETENU'),
    ('RECONSULTATION', 'RECONSULTATION'),
    ('REJET', 'REJET')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_bon_commande_statut (
    id_statut BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_bon_commande_statut(code, libelle) VALUES
    ('BROUILLON', 'BROUILLON'),
    ('ENVOYE', 'ENVOYE'),
    ('CONFIRME', 'CONFIRME'),
    ('PARTIELLEMENT_LIVRE', 'PARTIELLEMENT_LIVRE'),
    ('LIVRE', 'LIVRE'),
    ('ANNULE', 'ANNULE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_confirmation_commande_decision (
    id_decision BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_confirmation_commande_decision(code, libelle) VALUES
    ('CONFIRMEE', 'CONFIRMEE'),
    ('REFUSEE', 'REFUSEE'),
    ('MODIFICATION_DEMANDEE', 'MODIFICATION_DEMANDEE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_bon_reception_statut (
    id_statut BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_bon_reception_statut(code, libelle) VALUES
    ('BROUILLON', 'BROUILLON'),
    ('VALIDE', 'VALIDE'),
    ('ANNULE', 'ANNULE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_surplus_reception_statut (
    id_statut BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_surplus_reception_statut(code, libelle) VALUES
    ('EN_ATTENTE', 'EN_ATTENTE'),
    ('ACCEPTE', 'ACCEPTE'),
    ('REFUSE', 'REFUSE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_reclamation_type_reclamation (
    id_type_reclamation BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_reclamation_type_reclamation(code, libelle) VALUES
    ('DETERIORATION', 'DETERIORATION'),
    ('MAUVAISE_QUALITE', 'MAUVAISE_QUALITE'),
    ('NON_CONFORMITE', 'NON_CONFORMITE'),
    ('QUANTITE_MANQUANTE', 'QUANTITE_MANQUANTE'),
    ('DEFAUT_FONCTIONNEMENT', 'DEFAUT_FONCTIONNEMENT'),
    ('AUTRE', 'AUTRE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_reclamation_solution_demandee (
    id_solution_demandee BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_reclamation_solution_demandee(code, libelle) VALUES
    ('REMPLACEMENT', 'REMPLACEMENT'),
    ('REPARATION', 'REPARATION'),
    ('AVOIR', 'AVOIR'),
    ('REMBOURSEMENT', 'REMBOURSEMENT'),
    ('AUTRE', 'AUTRE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_reclamation_statut (
    id_statut BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_reclamation_statut(code, libelle) VALUES
    ('BROUILLON', 'BROUILLON'),
    ('ENVOYEE', 'ENVOYEE'),
    ('EN_ATTENTE_REPONSE', 'EN_ATTENTE_REPONSE'),
    ('ACCEPTEE', 'ACCEPTEE'),
    ('REFUSEE', 'REFUSEE'),
    ('REMPLACEMENT_EN_ATTENTE', 'REMPLACEMENT_EN_ATTENTE'),
    ('RESOLUE', 'RESOLUE'),
    ('ANNULEE', 'ANNULEE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_reponse_reclamation_solution_proposee (
    id_solution_proposee BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_reponse_reclamation_solution_proposee(code, libelle) VALUES
    ('REMPLACEMENT', 'REMPLACEMENT'),
    ('REPARATION', 'REPARATION'),
    ('AVOIR', 'AVOIR'),
    ('REMBOURSEMENT', 'REMBOURSEMENT'),
    ('REFUS', 'REFUS'),
    ('AUTRE', 'AUTRE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_reponse_reclamation_statut_decision (
    id_statut_decision BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_reponse_reclamation_statut_decision(code, libelle) VALUES
    ('PROPOSEE', 'PROPOSEE'),
    ('ACCEPTEE', 'ACCEPTEE'),
    ('REFUSEE', 'REFUSEE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_bon_retour_statut (
    id_statut BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_bon_retour_statut(code, libelle) VALUES
    ('BROUILLON', 'BROUILLON'),
    ('VALIDE', 'VALIDE'),
    ('REMIS_FOURNISSEUR', 'REMIS_FOURNISSEUR'),
    ('ANNULE', 'ANNULE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_bon_retour_ligne_motif (
    id_motif BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_bon_retour_ligne_motif(code, libelle) VALUES
    ('MAUVAIS_PRODUIT', 'MAUVAIS_PRODUIT'),
    ('MAUVAISE_QUALITE', 'MAUVAISE_QUALITE'),
    ('QUANTITE', 'QUANTITE'),
    ('DETERIORATION', 'DETERIORATION'),
    ('SURPLUS_REFUSE', 'SURPLUS_REFUSE'),
    ('AUTRE', 'AUTRE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_facture_fournisseur_statut_controle (
    id_statut_controle BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_facture_fournisseur_statut_controle(code, libelle) VALUES
    ('A_CONTROLER', 'A_CONTROLER'),
    ('CONFORME', 'CONFORME'),
    ('BLOQUEE', 'BLOQUEE'),
    ('EXCEPTION', 'EXCEPTION'),
    ('ANNULEE', 'ANNULEE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS ref_paiement_mode_paiement (
    id_mode_paiement BIGSERIAL PRIMARY KEY,
    code TEXT NOT NULL UNIQUE,
    libelle TEXT NOT NULL
);

INSERT INTO ref_paiement_mode_paiement(code, libelle) VALUES
    ('VIREMENT', 'VIREMENT'),
    ('CHEQUE', 'CHEQUE'),
    ('ESPECES', 'ESPECES'),
    ('MOBILE_MONEY', 'MOBILE_MONEY'),
    ('AUTRE', 'AUTRE')
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------------
-- 1. REFERENTIELS
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS article (
    id_article       BIGSERIAL PRIMARY KEY,
    code             VARCHAR(30) NOT NULL UNIQUE,
    designation      VARCHAR(150) NOT NULL,
    description      TEXT,
    unite            VARCHAR(30) NOT NULL DEFAULT 'piece',
    actif            BOOLEAN NOT NULL DEFAULT TRUE,
    date_creation    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Aucun référentiel fournisseur séparé : un fournisseur est un compte existant
-- dans responsable, dont le rôle dans role est « Fournisseur » (id_role = 11).
-- Les colonnes id_fournisseur ci-dessous référencent donc responsable.id_responsable.
-- Le compte responsable contient déjà l'email et le mot de passe de connexion.
-- Ne pas créer un second email/mot de passe ni stocker ici les coordonnées
-- d'une entreprise fournisseur (hors périmètre actuel).

CREATE TABLE IF NOT EXISTS centre_cout (
    id_centre_cout BIGSERIAL PRIMARY KEY,
    code           VARCHAR(30) UNIQUE,
    libelle        VARCHAR(120) NOT NULL,
    id_dept        INTEGER REFERENCES departement(id_dept)
);

CREATE TABLE IF NOT EXISTS budget (
    id_budget       BIGSERIAL PRIMARY KEY,
    id_centre_cout  BIGINT NOT NULL REFERENCES centre_cout(id_centre_cout),
    annee           INTEGER NOT NULL CHECK (annee >= 2000),
    montant_alloue  NUMERIC(15,2) NOT NULL CHECK (montant_alloue >= 0),
    UNIQUE (id_centre_cout, annee)
);

-- ---------------------------------------------------------------------------
-- 2. DEMANDE D'ACHAT ET VALIDATION DU DIRECTEUR DE DEPARTEMENT
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS demande_achat (
    id_da             BIGSERIAL PRIMARY KEY,
    numero            VARCHAR(30) NOT NULL UNIQUE,
    id_dept           INTEGER NOT NULL REFERENCES departement(id_dept),
    id_createur       INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_centre_cout    BIGINT REFERENCES centre_cout(id_centre_cout),
    justification     TEXT NOT NULL,
    date_souhaitee    DATE,
    id_priorite BIGINT NOT NULL REFERENCES ref_demande_achat_priorite(id_priorite),
    id_statut BIGINT NOT NULL REFERENCES ref_demande_achat_statut(id_statut),
    date_creation     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_soumission   TIMESTAMP,
    date_modification TIMESTAMP,
    CHECK (date_soumission IS NULL OR date_soumission >= date_creation)
);

CREATE TABLE IF NOT EXISTS da_ligne (
    id_da_ligne          BIGSERIAL PRIMARY KEY,
    id_da                BIGINT NOT NULL REFERENCES demande_achat(id_da) ON DELETE CASCADE,
    id_article           BIGINT NOT NULL REFERENCES article(id_article),
    quantite_demandee    NUMERIC(14,3) NOT NULL CHECK (quantite_demandee > 0),
    quantite_stock       NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (quantite_stock >= 0),
    quantite_a_acheter   NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (quantite_a_acheter >= 0),
    specification        TEXT,
    UNIQUE (id_da, id_article),
    CHECK (quantite_stock + quantite_a_acheter <= quantite_demandee)
);

CREATE TABLE IF NOT EXISTS validation_da (
    id_validation   BIGSERIAL PRIMARY KEY,
    id_da           BIGINT NOT NULL REFERENCES demande_achat(id_da) ON DELETE CASCADE,
    id_validateur   INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_decision BIGINT NOT NULL REFERENCES ref_validation_da_decision(id_decision),
    commentaire     TEXT,
    date_decision   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Une seule validation finale de directeur par DA. Les retours/corrections
-- successifs peuvent être conservés dans une table d'historique distincte
-- si l'application autorise plusieurs cycles de validation.
CREATE UNIQUE INDEX IF NOT EXISTS uq_validation_da_finale
ON validation_da(id_da)
WHERE decision IN ('APPROUVEE','REJETEE');

-- ---------------------------------------------------------------------------
-- 3. CONTROLE DU STOCK ET MOUVEMENTS
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS mouvement_stock (
    id_mouvement    BIGSERIAL PRIMARY KEY,
    id_article      BIGINT NOT NULL REFERENCES article(id_article),
    id_type_mouvement BIGINT NOT NULL REFERENCES ref_mouvement_stock_type_mouvement(id_type_mouvement),
    quantite        NUMERIC(14,3) NOT NULL CHECK (quantite > 0),
    id_signe BIGINT NOT NULL REFERENCES ref_mouvement_stock_signe(id_signe),
    id_statut_stock BIGINT NOT NULL REFERENCES ref_mouvement_stock_statut_stock(id_statut_stock),
    id_responsable  INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_mouvement  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reference_type  VARCHAR(30),
    reference_id    BIGINT,
    commentaire     TEXT
);
CREATE INDEX IF NOT EXISTS idx_mouvement_stock_article
ON mouvement_stock(id_article, statut_stock, date_mouvement);

-- Stock disponible = somme(quantite * signe) pour le statut DISPONIBLE.
-- Le backend doit verifier qu'une sortie ne rend pas le stock negatif.

-- ---------------------------------------------------------------------------
-- 4. CONSULTATION ET DEVIS FOURNISSEURS
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS consultation (
    id_consultation BIGSERIAL PRIMARY KEY,
    numero          VARCHAR(30) NOT NULL UNIQUE,
    id_da           BIGINT NOT NULL REFERENCES demande_achat(id_da),
    id_acheteur     INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_statut BIGINT NOT NULL REFERENCES ref_consultation_statut(id_statut),
    date_creation   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_cloture    TIMESTAMP,
    commentaire     TEXT
);

-- id_fournisseur = responsable.id_responsable du compte ayant le role Fournisseur.
-- Le backend doit vérifier que responsable.id_role correspond bien au rôle Fournisseur.
CREATE TABLE IF NOT EXISTS consultation_fournisseur (
    id_consultation_fournisseur BIGSERIAL PRIMARY KEY,
    id_consultation             BIGINT NOT NULL REFERENCES consultation(id_consultation) ON DELETE CASCADE,
    id_fournisseur              INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_invitation             TIMESTAMP,
    id_statut BIGINT NOT NULL REFERENCES ref_consultation_fournisseur_statut(id_statut),
    UNIQUE (id_consultation, id_fournisseur)
);

CREATE TABLE IF NOT EXISTS devis_fournisseur (
    id_devis               BIGSERIAL PRIMARY KEY,
    id_consultation_fournisseur BIGINT NOT NULL UNIQUE
                              REFERENCES consultation_fournisseur(id_consultation_fournisseur)
                              ON DELETE CASCADE,
    numero_devis           VARCHAR(60),
    date_devis             DATE NOT NULL,
    date_validite          DATE,
    delai_livraison_jours  INTEGER CHECK (delai_livraison_jours >= 0),
    delai_paiement_jours   INTEGER CHECK (delai_paiement_jours >= 0),
    frais_livraison        NUMERIC(15,2) NOT NULL DEFAULT 0 CHECK (frais_livraison >= 0),
    conditions             TEXT,
    fichier_pdf            TEXT,
    date_saisie             TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS devis_ligne (
    id_devis_ligne BIGSERIAL PRIMARY KEY,
    id_devis       BIGINT NOT NULL REFERENCES devis_fournisseur(id_devis) ON DELETE CASCADE,
    id_da_ligne    BIGINT NOT NULL REFERENCES da_ligne(id_da_ligne),
    quantite       NUMERIC(14,3) NOT NULL CHECK (quantite > 0),
    prix_unitaire  NUMERIC(15,2) NOT NULL CHECK (prix_unitaire >= 0),
    taux_tva       NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (taux_tva >= 0),
    UNIQUE (id_devis, id_da_ligne)
);

CREATE TABLE IF NOT EXISTS critere_comparaison (
    id_critere  BIGSERIAL PRIMARY KEY,
    code        VARCHAR(30) NOT NULL UNIQUE,
    libelle     VARCHAR(100) NOT NULL,
    poids       NUMERIC(5,2) NOT NULL CHECK (poids >= 0 AND poids <= 100),
    actif       BOOLEAN NOT NULL DEFAULT TRUE
);
-- Pondérations d'exemple à valider par l'entreprise.
INSERT INTO critere_comparaison(code, libelle, poids)
VALUES ('PRIX','Prix',50), ('LIVRAISON','Delai de livraison',30),
       ('PAIEMENT','Delai de paiement',20)
ON CONFLICT (code) DO NOTHING;

-- Seuils de tolérance configurables. Valeurs ci-dessous = exemples seulement.
-- Un seuil est versionné par date de validité ; ne pas écraser les seuils déjà
-- utilisés par une analyse comparative.
CREATE TABLE IF NOT EXISTS seuil_critere (
    id_seuil          BIGSERIAL PRIMARY KEY,
    code_critere      VARCHAR(30) NOT NULL REFERENCES critere_comparaison(code),
    valeur_seuil      NUMERIC(12,3) NOT NULL CHECK (valeur_seuil >= 0),
    id_unite BIGINT NOT NULL REFERENCES ref_seuil_critere_unite(id_unite),
    date_debut_validite DATE NOT NULL DEFAULT CURRENT_DATE,
    date_fin_validite   DATE,
    actif             BOOLEAN NOT NULL DEFAULT TRUE,
    commentaire       TEXT,
    CHECK (date_fin_validite IS NULL OR date_fin_validite >= date_debut_validite)
);

-- Paramètres d'exemple : prix 10 %, livraison 5 jours, paiement 30 jours.
-- À adapter/valider avec l'entreprise avant utilisation en production.
INSERT INTO seuil_critere(code_critere, valeur_seuil, id_unite, commentaire)
SELECT v.code, v.valeur, u.id_unite, 'Valeur illustrative a valider par l entreprise'
FROM (VALUES
    ('PRIX', 10.000::NUMERIC, 'POURCENT'),
    ('LIVRAISON', 5.000::NUMERIC, 'JOUR'),
    ('PAIEMENT', 30.000::NUMERIC, 'JOUR')
) AS v(code, valeur, unite)
JOIN ref_seuil_critere_unite u ON u.code = v.unite
WHERE NOT EXISTS (
    SELECT 1 FROM seuil_critere s
    WHERE s.code_critere = v.code AND s.actif = TRUE
      AND s.date_fin_validite IS NULL
);

-- Une analyse est créée pour une consultation. Elle fige les paramètres
-- appliqués afin que les résultats passés restent auditables.
CREATE TABLE IF NOT EXISTS analyse_comparative (
    id_analyse       BIGSERIAL PRIMARY KEY,
    id_consultation  BIGINT NOT NULL REFERENCES consultation(id_consultation),
    id_createur      INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_analyse     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    commentaire      TEXT,
    id_statut BIGINT NOT NULL REFERENCES ref_analyse_comparative_statut(id_statut)
);

-- Photographie des pondérations et seuils effectivement appliqués.
CREATE TABLE IF NOT EXISTS analyse_comparative_critere (
    id_analyse_critere BIGSERIAL PRIMARY KEY,
    id_analyse         BIGINT NOT NULL REFERENCES analyse_comparative(id_analyse) ON DELETE CASCADE,
    code_critere       VARCHAR(30) NOT NULL REFERENCES critere_comparaison(code),
    poids_applique     NUMERIC(5,2) NOT NULL CHECK (poids_applique >= 0 AND poids_applique <= 100),
    seuil_applique     NUMERIC(12,3),
    id_unite BIGINT REFERENCES ref_seuil_critere_unite(id_unite),
    valeur_reference   NUMERIC(15,3),
    UNIQUE (id_analyse, code_critere)
);

-- Une ligne par offre et critère : valeur comparée, écart défavorable,
-- seuil figé, alerte, note et contribution au score.
CREATE TABLE IF NOT EXISTS evaluation_devis (
    id_evaluation      BIGSERIAL PRIMARY KEY,
    id_analyse         BIGINT NOT NULL REFERENCES analyse_comparative(id_analyse) ON DELETE CASCADE,
    id_devis           BIGINT NOT NULL REFERENCES devis_fournisseur(id_devis) ON DELETE CASCADE,
    code_critere       VARCHAR(30) NOT NULL REFERENCES critere_comparaison(code),
    valeur_comparee    NUMERIC(15,3) NOT NULL,
    ecart_defavorable  NUMERIC(15,3) NOT NULL DEFAULT 0,
    ecart_pourcentage  NUMERIC(9,3),
    seuil_applique     NUMERIC(12,3),
    depasse_seuil      BOOLEAN NOT NULL DEFAULT FALSE,
    note               NUMERIC(6,2) NOT NULL CHECK (note >= 0 AND note <= 100),
    poids_applique     NUMERIC(5,2) NOT NULL CHECK (poids_applique >= 0 AND poids_applique <= 100),
    score_pondere      NUMERIC(8,3) NOT NULL,
    commentaire        TEXT,
    UNIQUE (id_analyse, id_devis, code_critere)
);

-- Résultat global par devis pour une analyse donnée.
CREATE TABLE IF NOT EXISTS resultat_comparaison (
    id_resultat       BIGSERIAL PRIMARY KEY,
    id_analyse        BIGINT NOT NULL REFERENCES analyse_comparative(id_analyse) ON DELETE CASCADE,
    id_devis          BIGINT NOT NULL REFERENCES devis_fournisseur(id_devis) ON DELETE CASCADE,
    montant_total     NUMERIC(15,2) NOT NULL CHECK (montant_total >= 0),
    score_final       NUMERIC(8,3) NOT NULL CHECK (score_final >= 0 AND score_final <= 100),
    nombre_seuils_depasse INTEGER NOT NULL DEFAULT 0 CHECK (nombre_seuils_depasse >= 0),
    id_statut_seuils BIGINT NOT NULL REFERENCES ref_resultat_comparaison_statut_seuils(id_statut_seuils),
    UNIQUE (id_analyse, id_devis)
);

CREATE TABLE IF NOT EXISTS decision_achat (
    id_decision       BIGSERIAL PRIMARY KEY,
    id_consultation   BIGINT NOT NULL REFERENCES consultation(id_consultation),
    id_devis_retenu   BIGINT REFERENCES devis_fournisseur(id_devis),
    id_decideur       INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_decision BIGINT NOT NULL REFERENCES ref_decision_achat_decision(id_decision),
    motif             TEXT,
    date_decision     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------------
-- 5. BON DE COMMANDE : une DA peut produire plusieurs commandes
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS bon_commande (
    id_bc                 BIGSERIAL PRIMARY KEY,
    numero                VARCHAR(30) NOT NULL UNIQUE,
    id_da                 BIGINT NOT NULL REFERENCES demande_achat(id_da),
    id_fournisseur        INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_devis              BIGINT REFERENCES devis_fournisseur(id_devis),
    id_createur           INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_bc               DATE NOT NULL DEFAULT CURRENT_DATE,
    delai_livraison_jours INTEGER CHECK (delai_livraison_jours >= 0),
    delai_paiement_jours  INTEGER CHECK (delai_paiement_jours >= 0),
    conditions            TEXT,
    id_statut BIGINT NOT NULL REFERENCES ref_bon_commande_statut(id_statut),
    date_envoi            TIMESTAMP,
    date_confirmation     TIMESTAMP
);

CREATE TABLE IF NOT EXISTS bc_ligne (
    id_bc_ligne    BIGSERIAL PRIMARY KEY,
    id_bc          BIGINT NOT NULL REFERENCES bon_commande(id_bc) ON DELETE CASCADE,
    id_da_ligne    BIGINT NOT NULL REFERENCES da_ligne(id_da_ligne),
    quantite       NUMERIC(14,3) NOT NULL CHECK (quantite > 0),
    prix_unitaire  NUMERIC(15,2) NOT NULL CHECK (prix_unitaire >= 0),
    taux_tva       NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (taux_tva >= 0),
    UNIQUE (id_bc, id_da_ligne)
);

CREATE TABLE IF NOT EXISTS confirmation_commande (
    id_confirmation BIGSERIAL PRIMARY KEY,
    id_bc            BIGINT NOT NULL REFERENCES bon_commande(id_bc) ON DELETE CASCADE,
    id_responsable   INTEGER REFERENCES responsable(id_responsable),
    id_decision BIGINT NOT NULL REFERENCES ref_confirmation_commande_decision(id_decision),
    commentaire      TEXT,
    date_reponse     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------------
-- 6. BL FOURNISSEUR ET BONS DE RECEPTION INTERNES (réceptions multiples)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS bon_livraison (
    id_bl                 BIGSERIAL PRIMARY KEY,
    id_bc                 BIGINT NOT NULL REFERENCES bon_commande(id_bc),
    numero_bl_fournisseur VARCHAR(60) NOT NULL,
    date_livraison        DATE NOT NULL,
    nom_livreur           VARCHAR(120),
    fichier_bl            TEXT,
    UNIQUE (id_bc, numero_bl_fournisseur)
);

CREATE TABLE IF NOT EXISTS bon_reception (
    id_br            BIGSERIAL PRIMARY KEY,
    numero           VARCHAR(30) NOT NULL UNIQUE,
    id_bc            BIGINT NOT NULL REFERENCES bon_commande(id_bc),
    id_bl            BIGINT REFERENCES bon_livraison(id_bl),
    id_magasinier    INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_reception   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    id_statut BIGINT NOT NULL REFERENCES ref_bon_reception_statut(id_statut),
    date_validation  TIMESTAMP
);

CREATE TABLE IF NOT EXISTS br_ligne (
    id_br_ligne       BIGSERIAL PRIMARY KEY,
    id_br             BIGINT NOT NULL REFERENCES bon_reception(id_br) ON DELETE CASCADE,
    id_bc_ligne       BIGINT NOT NULL REFERENCES bc_ligne(id_bc_ligne),
    quantite_recue    NUMERIC(14,3) NOT NULL CHECK (quantite_recue >= 0),
    quantite_acceptee NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (quantite_acceptee >= 0),
    quantite_refusee  NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (quantite_refusee >= 0),
    quantite_quarantaine NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (quantite_quarantaine >= 0),
    commentaire       TEXT,
    CHECK (quantite_recue = quantite_acceptee + quantite_refusee + quantite_quarantaine),
    UNIQUE (id_br, id_bc_ligne)
);

-- ---------------------------------------------------------------------------
-- 7. SURPLUS : demande puis décision du Directeur Achat
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS surplus_reception (
    id_surplus       BIGSERIAL PRIMARY KEY,
    id_br_ligne      BIGINT NOT NULL REFERENCES br_ligne(id_br_ligne),
    quantite_surplus NUMERIC(14,3) NOT NULL CHECK (quantite_surplus > 0),
    id_statut BIGINT NOT NULL REFERENCES ref_surplus_reception_statut(id_statut),
    id_demandeur     INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_decideur      INTEGER REFERENCES responsable(id_responsable),
    motif            TEXT,
    date_demande     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_decision    TIMESTAMP
);

-- Le surplus est gardé en attente. Si accepté, enregistrer l'accord commercial
-- (et un avenant/complément de commande si requis) avant de le rendre disponible.

-- ---------------------------------------------------------------------------
-- 8. RECLAMATIONS APRES RECEPTION ET REPONSES FOURNISSEUR
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS reclamation (
    id_reclamation  BIGSERIAL PRIMARY KEY,
    numero          VARCHAR(30) NOT NULL UNIQUE,
    id_bc_ligne     BIGINT NOT NULL REFERENCES bc_ligne(id_bc_ligne),
    id_br_ligne     BIGINT NOT NULL REFERENCES br_ligne(id_br_ligne),
    id_type_reclamation BIGINT NOT NULL REFERENCES ref_reclamation_type_reclamation(id_type_reclamation),
    quantite        NUMERIC(14,3) NOT NULL CHECK (quantite > 0),
    description     TEXT NOT NULL,
    date_constatation DATE NOT NULL DEFAULT CURRENT_DATE,
    id_solution_demandee BIGINT NOT NULL REFERENCES ref_reclamation_solution_demandee(id_solution_demandee),
    id_statut BIGINT NOT NULL REFERENCES ref_reclamation_statut(id_statut),
    id_createur     INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_fournisseur  INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_creation  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    date_envoi     TIMESTAMP
);

CREATE TABLE IF NOT EXISTS reclamation_piece (
    id_piece         BIGSERIAL PRIMARY KEY,
    id_reclamation   BIGINT NOT NULL REFERENCES reclamation(id_reclamation) ON DELETE CASCADE,
    chemin_fichier   TEXT NOT NULL,
    nom_fichier      VARCHAR(255),
    type_mime        VARCHAR(100),
    date_ajout       TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS reponse_reclamation (
    id_reponse       BIGSERIAL PRIMARY KEY,
    id_reclamation   BIGINT NOT NULL REFERENCES reclamation(id_reclamation) ON DELETE CASCADE,
    id_responsable   INTEGER REFERENCES responsable(id_responsable),
    reponse_fournisseur TEXT NOT NULL,
    id_solution_proposee BIGINT  REFERENCES ref_reponse_reclamation_solution_proposee(id_solution_proposee),
    id_statut_decision BIGINT NOT NULL REFERENCES ref_reponse_reclamation_statut_decision(id_statut_decision),
    date_reponse     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- ---------------------------------------------------------------------------
-- 9. RETOURS FOURNISSEUR
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS bon_retour (
    id_retour       BIGSERIAL PRIMARY KEY,
    numero          VARCHAR(30) NOT NULL UNIQUE,
    id_bc           BIGINT NOT NULL REFERENCES bon_commande(id_bc),
    id_fournisseur  INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_reclamation  BIGINT REFERENCES reclamation(id_reclamation),
    id_createur     INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_retour     DATE NOT NULL DEFAULT CURRENT_DATE,
    id_statut BIGINT NOT NULL REFERENCES ref_bon_retour_statut(id_statut),
    commentaire     TEXT
);

CREATE TABLE IF NOT EXISTS bon_retour_ligne (
    id_retour_ligne BIGSERIAL PRIMARY KEY,
    id_retour       BIGINT NOT NULL REFERENCES bon_retour(id_retour) ON DELETE CASCADE,
    id_br_ligne     BIGINT REFERENCES br_ligne(id_br_ligne),
    id_article      BIGINT NOT NULL REFERENCES article(id_article),
    quantite        NUMERIC(14,3) NOT NULL CHECK (quantite > 0),
    id_motif BIGINT NOT NULL REFERENCES ref_bon_retour_ligne_motif(id_motif),
    commentaire      TEXT
);

-- ---------------------------------------------------------------------------
-- 10. FACTURES FOURNISSEUR, LIGNES ET AVOIRS
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS facture_fournisseur (
    id_facture       BIGSERIAL PRIMARY KEY,
    numero_interne   VARCHAR(30) NOT NULL UNIQUE,
    numero_facture   VARCHAR(60) NOT NULL,
    id_fournisseur   INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_bc            BIGINT NOT NULL REFERENCES bon_commande(id_bc),
    date_facture     DATE NOT NULL,
    date_echeance    DATE,
    fichier_pdf      TEXT,
    id_statut_controle BIGINT NOT NULL REFERENCES ref_facture_fournisseur_statut_controle(id_statut_controle),
    motif_blocage    TEXT,
    id_comptable     INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_saisie      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE (id_fournisseur, numero_facture),
    CHECK (date_echeance IS NULL OR date_echeance >= date_facture)
);

CREATE TABLE IF NOT EXISTS facture_ligne (
    id_facture_ligne BIGSERIAL PRIMARY KEY,
    id_facture       BIGINT NOT NULL REFERENCES facture_fournisseur(id_facture) ON DELETE CASCADE,
    id_bc_ligne      BIGINT NOT NULL REFERENCES bc_ligne(id_bc_ligne),
    quantite_facturee NUMERIC(14,3) NOT NULL CHECK (quantite_facturee > 0),
    prix_unitaire    NUMERIC(15,2) NOT NULL CHECK (prix_unitaire >= 0),
    taux_tva         NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (taux_tva >= 0)
);

CREATE TABLE IF NOT EXISTS avoir_fournisseur (
    id_avoir         BIGSERIAL PRIMARY KEY,
    numero_avoir     VARCHAR(60) NOT NULL,
    id_fournisseur   INTEGER NOT NULL REFERENCES responsable(id_responsable),
    id_facture       BIGINT REFERENCES facture_fournisseur(id_facture),
    id_reclamation   BIGINT REFERENCES reclamation(id_reclamation),
    date_avoir       DATE NOT NULL,
    montant_ht       NUMERIC(15,2) NOT NULL CHECK (montant_ht > 0),
    taux_tva         NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (taux_tva >= 0),
    fichier_pdf      TEXT,
    motif            TEXT,
    UNIQUE (id_fournisseur, numero_avoir)
);

-- ---------------------------------------------------------------------------
-- 11. PAIEMENTS (un paiement peut couvrir plusieurs factures)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS paiement (
    id_paiement      BIGSERIAL PRIMARY KEY,
    numero           VARCHAR(30) NOT NULL UNIQUE,
    id_fournisseur   INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_paiement    DATE NOT NULL DEFAULT CURRENT_DATE,
    montant          NUMERIC(15,2) NOT NULL CHECK (montant > 0),
    id_mode_paiement BIGINT NOT NULL REFERENCES ref_paiement_mode_paiement(id_mode_paiement),
    reference        VARCHAR(100),
    justificatif     TEXT,
    id_responsable   INTEGER NOT NULL REFERENCES responsable(id_responsable),
    date_saisie      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS paiement_facture (
    id_paiement      BIGINT NOT NULL REFERENCES paiement(id_paiement) ON DELETE CASCADE,
    id_facture       BIGINT NOT NULL REFERENCES facture_fournisseur(id_facture),
    montant_affecte  NUMERIC(15,2) NOT NULL CHECK (montant_affecte > 0),
    PRIMARY KEY (id_paiement, id_facture)
);

-- ---------------------------------------------------------------------------
-- 12. HISTORIQUE / NOTIFICATIONS
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS historique_achat (
    id_historique   BIGSERIAL PRIMARY KEY,
    entite          VARCHAR(40) NOT NULL,
    id_entite       BIGINT NOT NULL,
    action          VARCHAR(50) NOT NULL,
    id_responsable  INTEGER REFERENCES responsable(id_responsable),
    commentaire     TEXT,
    date_action     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS notification_achat (
    id_notification BIGSERIAL PRIMARY KEY,
    id_responsable  INTEGER REFERENCES responsable(id_responsable),
    id_fournisseur  INTEGER REFERENCES responsable(id_responsable),
    titre           VARCHAR(150) NOT NULL,
    message         TEXT NOT NULL,
    lien_interne    TEXT,
    lu              BOOLEAN NOT NULL DEFAULT FALSE,
    date_creation   TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (id_responsable IS NOT NULL OR id_fournisseur IS NOT NULL)
);

-- ---------------------------------------------------------------------------
-- 13. INDEX UTILES
-- ---------------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_da_dept_statut
ON demande_achat(id_dept, id_statut);

CREATE INDEX IF NOT EXISTS idx_consultation_da
ON consultation(id_da);

CREATE INDEX IF NOT EXISTS idx_seuil_critere_actif
ON seuil_critere(code_critere, actif, date_debut_validite, date_fin_validite);

CREATE INDEX IF NOT EXISTS idx_analyse_comparative_consultation
ON analyse_comparative(id_consultation, date_analyse);

CREATE INDEX IF NOT EXISTS idx_evaluation_devis_analyse
ON evaluation_devis(id_analyse, id_devis);

CREATE INDEX IF NOT EXISTS idx_bc_da_fournisseur
ON bon_commande(id_da, id_fournisseur);

CREATE INDEX IF NOT EXISTS idx_br_bc
ON bon_reception(id_bc, id_statut);

CREATE INDEX IF NOT EXISTS idx_reclamation_fournisseur_statut
ON reclamation(id_fournisseur, id_statut);

CREATE INDEX IF NOT EXISTS idx_facture_fournisseur_statut
ON facture_fournisseur(id_fournisseur, id_statut_controle);

-- ============================================================================
-- FIN DU SCHEMA
--
-- A IMPLEMENTER DANS LE BACKEND :
-- - calculer le stock disponible a partir des mouvements ;
-- - calculer le RLA par ligne de BC a partir des receptions validees ;
-- - calculer les totaux, notes et scores des devis ;
-- - controler que le directeur valideur correspond au directeur du departement ;
-- - controler que chaque id_fournisseur référence un responsable ayant le role Fournisseur ;
-- - filtrer chaque consultation/commande/réclamation sur le compte fournisseur connecté ;
-- - controler les quantites cumulatives, surplus et retours dans une transaction ;
-- - ne pas rendre disponibles les quantites en quarantaine ;
-- - rapprocher BC + receptions conformes + facture + avoirs avant paiement.
-- ============================================================================
