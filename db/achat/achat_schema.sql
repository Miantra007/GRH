-- =====================================================================
-- ACHAT : schéma du processus achat, rattaché à la base GRH
-- Uniquement des tables (PK, FK, UNIQUE, CHECK) : aucune fonction,
-- aucun trigger, aucune vue, aucune séquence créée à la main.
-- Exécution (APRÈS grh_schema.sql) : psql -U postgres -f achat_schema.sql
--
-- Chaîne : DA -> pro-formas -> approbation -> BC -> BL/BR -> facture -> paiement
-- Acteurs : la table "responsable" (email + mot de passe) de la base GRH.
-- Les statuts / types / motifs sont des tables de référence (section 1) ;
-- leurs id sont fixes, car certains CHECK s'y réfèrent.
-- =====================================================================
\c grh

-- ---------------------------------------------------------------------
-- 0. RÔLES MANQUANTS dans la table role de la base GRH
-- ---------------------------------------------------------------------
INSERT INTO role (libelle)
SELECT t.v
FROM (VALUES ('Direction générale'), ('Acheteur'), ('Magasinier'),
             ('Demandeur'), ('Comptable')) AS t(v)
WHERE NOT EXISTS (SELECT 1 FROM role r WHERE r.libelle = t.v);

-- ---------------------------------------------------------------------
-- 1. TABLES DE RÉFÉRENCE (statuts, types, motifs)
-- ---------------------------------------------------------------------
CREATE TABLE type_demande          (id_type_demande INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE priorite_choix        (id_priorite_choix INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE statut_da             (id_statut_da INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE decision              (id_decision INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE statut_bc             (id_statut_bc INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE statut_bc_version     (id_statut_bc_version INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE statut_br             (id_statut_br INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE statut_rapprochement  (id_statut_rapprochement INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE statut_paiement       (id_statut_paiement INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE statut_stock          (id_statut_stock INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE type_mouvement        (id_type_mouvement INTEGER PRIMARY KEY, libelle VARCHAR(40) NOT NULL UNIQUE);
CREATE TABLE statut_surplus        (id_statut_surplus INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE motif_reclamation     (id_motif_reclamation INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE statut_reclamation    (id_statut_reclamation INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE resolution_reclamation(id_resolution INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE motif_retour          (id_motif_retour INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);
CREATE TABLE mode_paiement         (id_mode_paiement INTEGER PRIMARY KEY, libelle VARCHAR(30) NOT NULL UNIQUE);

INSERT INTO type_demande VALUES (1, 'MP'), (2, 'HMP');
INSERT INTO priorite_choix VALUES (1, 'DELAI'), (2, 'MARGE');
INSERT INTO statut_da VALUES (1, 'BROUILLON'), (2, 'SOUMIS'), (3, 'APPROUVE'), (4, 'REJETE'), (5, 'COMMANDE'), (6, 'SERVIE_STOCK');
INSERT INTO decision VALUES (1, 'APPROUVE'), (2, 'REJETE');
INSERT INTO statut_bc VALUES (1, 'EN_PREPARATION'), (2, 'APPROUVE'), (3, 'ENVOYE'), (4, 'PARTIEL'), (5, 'RECU'), (6, 'ANNULE');
INSERT INTO statut_bc_version VALUES (1, 'BROUILLON'), (2, 'EN_APPROBATION'), (3, 'APPROUVE'), (4, 'REJETE');
INSERT INTO statut_br VALUES (1, 'BROUILLON'), (2, 'VALIDE'), (3, 'ANNULE');
INSERT INTO statut_rapprochement VALUES (1, 'A_RAPPROCHER'), (2, 'CONFORME'), (3, 'BLOQUEE'), (4, 'EXCEPTION');
INSERT INTO statut_paiement VALUES (1, 'A_PAYER'), (2, 'PARTIELLEMENT_PAYEE'), (3, 'SOLDEE');
INSERT INTO statut_stock VALUES (1, 'DISPONIBLE'), (2, 'LOT_40');
INSERT INTO type_mouvement VALUES (1, 'ENTREE_RECEPTION'), (2, 'SORTIE_DISPATCH'), (3, 'SORTIE_RETOUR_FOURNISSEUR'),
                                  (4, 'BASCULE_LOT'), (5, 'AJUSTEMENT');
INSERT INTO statut_surplus VALUES (1, 'DEMANDE'), (2, 'ACCEPTE'), (3, 'REFUSE');
INSERT INTO motif_reclamation VALUES (1, 'DETERIORATION'), (2, 'MAUVAISE_QUALITE'), (3, 'AUTRE');
INSERT INTO statut_reclamation VALUES (1, 'OUVERTE'), (2, 'ENVOYEE'), (3, 'RESOLUE');
INSERT INTO resolution_reclamation VALUES (1, 'REMPLACEMENT'), (2, 'AVOIR'), (3, 'AUTRE');
INSERT INTO motif_retour VALUES (1, 'MAUVAIS_PRODUIT'), (2, 'MAUVAISE_QUALITE'), (3, 'QUANTITE'), (4, 'DETERIORATION'), (5, 'AUTRE');
INSERT INTO mode_paiement VALUES (1, 'VIREMENT'), (2, 'CHEQUE'), (3, 'ESPECES'), (4, 'MOBILE_MONEY');

-- ---------------------------------------------------------------------
-- 2. RÉFÉRENTIELS MÉTIER
-- ---------------------------------------------------------------------
CREATE TABLE unite_mesure (
    id_unite SERIAL PRIMARY KEY,
    code     VARCHAR(10) NOT NULL UNIQUE,
    libelle  VARCHAR(50) NOT NULL
);

-- Taux historisés : un document garde le taux appliqué à sa date
CREATE TABLE taux_tva (
    id_taux_tva SERIAL PRIMARY KEY,
    libelle     VARCHAR(50)  NOT NULL,
    taux        NUMERIC(5,2) NOT NULL CHECK (taux >= 0),
    date_debut  DATE         NOT NULL,
    date_fin    DATE,
    CHECK (date_fin IS NULL OR date_fin >= date_debut)
);

CREATE TABLE article (
    id_article       SERIAL PRIMARY KEY,
    code             VARCHAR(30)  NOT NULL UNIQUE,
    designation      VARCHAR(150) NOT NULL,
    id_type_demande  INTEGER      NOT NULL REFERENCES type_demande(id_type_demande),
    id_unite         INTEGER      NOT NULL REFERENCES unite_mesure(id_unite),
    actif            BOOLEAN      NOT NULL DEFAULT TRUE,
    UNIQUE (id_article, id_type_demande)
);

CREATE TABLE centre_cout (
    id_centre_cout SERIAL PRIMARY KEY,
    code           VARCHAR(20)  NOT NULL UNIQUE,
    libelle        VARCHAR(100) NOT NULL,
    id_dept        INTEGER REFERENCES departement(id_dept)
);

CREATE TABLE budget (
    id_budget       SERIAL PRIMARY KEY,
    id_centre_cout  INTEGER       NOT NULL REFERENCES centre_cout(id_centre_cout),
    annee           INTEGER       NOT NULL,
    montant_alloue  NUMERIC(15,2) NOT NULL CHECK (montant_alloue >= 0),
    UNIQUE (id_centre_cout, annee)
);

CREATE TABLE fournisseur (
    id_fournisseur SERIAL PRIMARY KEY,
    nom            VARCHAR(150) NOT NULL,
    email          VARCHAR(150),
    telephone      VARCHAR(30),
    adresse        VARCHAR(255),
    nif            VARCHAR(30),
    actif          BOOLEAN NOT NULL DEFAULT TRUE
);

-- ---------------------------------------------------------------------
-- 3. PARAMÈTRES (la ligne la plus récente fait foi, l'historique est gardé)
-- ---------------------------------------------------------------------
-- 2.6 : seuils sur l'écart de prix, de délai de livraison, de délai de paiement
CREATE TABLE parametre_consultation (
    id_parametre                   SERIAL PRIMARY KEY,
    nb_min_fournisseurs            INTEGER      NOT NULL DEFAULT 3 CHECK (nb_min_fournisseurs >= 1),
    seuil_ecart_prix_pct           NUMERIC(6,2) NOT NULL DEFAULT 10 CHECK (seuil_ecart_prix_pct >= 0),
    seuil_ecart_delai_livraison_j  INTEGER      NOT NULL DEFAULT 5  CHECK (seuil_ecart_delai_livraison_j >= 0),
    seuil_ecart_delai_paiement_j   INTEGER      NOT NULL DEFAULT 15 CHECK (seuil_ecart_delai_paiement_j >= 0),
    date_effet                     DATE         NOT NULL DEFAULT CURRENT_DATE,
    id_responsable                 INTEGER REFERENCES responsable(id_responsable)
);

-- 7.3 : tolérances du rapprochement à 3 pièces
CREATE TABLE tolerance_facture (
    id_tolerance        SERIAL PRIMARY KEY,
    tolerance_prix_pct  NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (tolerance_prix_pct >= 0),
    tolerance_qte_pct   NUMERIC(5,2) NOT NULL DEFAULT 0 CHECK (tolerance_qte_pct >= 0),
    date_effet          DATE         NOT NULL DEFAULT CURRENT_DATE,
    id_responsable      INTEGER REFERENCES responsable(id_responsable)
);

-- Module 3 : niveaux d'approbation (montant_max NULL = sans plafond)
CREATE TABLE niveau_approbation (
    niveau       INTEGER PRIMARY KEY CHECK (niveau > 0),
    libelle      VARCHAR(50)   NOT NULL,
    montant_max  NUMERIC(15,2) CHECK (montant_max IS NULL OR montant_max > 0),
    id_role      INTEGER REFERENCES role(id_role)       -- rôle exigé pour approuver ce niveau
);

-- Validations cumulatives (N1 puis N2 puis N3) ou non
CREATE TABLE parametre_approbation (
    id_parametre_approbation SERIAL PRIMARY KEY,
    cumulatif                BOOLEAN NOT NULL DEFAULT TRUE,
    date_effet               DATE    NOT NULL DEFAULT CURRENT_DATE
);

-- ---------------------------------------------------------------------
-- 4. MODULE 1 : DEMANDE D'ACHAT (DA)
-- ---------------------------------------------------------------------
CREATE TABLE demande_achat (
    id_da                        SERIAL PRIMARY KEY,
    numero                       VARCHAR(30) NOT NULL UNIQUE,            -- ex. DA-2026-00001
    id_type_demande              INTEGER     NOT NULL REFERENCES type_demande(id_type_demande),
    id_dept                      INTEGER     NOT NULL REFERENCES departement(id_dept),       -- service demandeur
    id_centre_cout               INTEGER     NOT NULL REFERENCES centre_cout(id_centre_cout),
    id_createur                  INTEGER     NOT NULL REFERENCES responsable(id_responsable),
    justification                VARCHAR(255) NOT NULL,
    date_souhaitee               DATE,
    id_priorite_choix            INTEGER     NOT NULL DEFAULT 1 REFERENCES priorite_choix(id_priorite_choix),
    id_statut_da                 INTEGER     NOT NULL DEFAULT 1 REFERENCES statut_da(id_statut_da),
    date_creation                TIMESTAMP   NOT NULL DEFAULT now(),
    date_soumission              TIMESTAMP,
    -- 1.3 HMP : validation par le chef hiérarchique
    id_valideur_hierarchique     INTEGER REFERENCES responsable(id_responsable),
    date_validation_hierarchique TIMESTAMP,
    -- Modules 2/3 : offre proposée par le système, puis choix final du directeur général
    id_proforma_propose          INTEGER,
    id_proforma_retenu           INTEGER,
    id_decideur_choix            INTEGER REFERENCES responsable(id_responsable),
    date_choix                   TIMESTAMP,
    motif_choix                  VARCHAR(255),
    UNIQUE (id_da, id_type_demande),
    UNIQUE (id_da, id_createur),
    -- HMP (type 2) : validation du chef obligatoire dès que la DA n'est plus BROUILLON (statut 1)
    CHECK (id_type_demande = 1 OR id_statut_da = 1 OR id_valideur_hierarchique IS NOT NULL),
    CHECK (id_valideur_hierarchique IS NULL OR id_valideur_hierarchique <> id_createur),
    CHECK (id_proforma_retenu IS NULL OR id_decideur_choix IS NOT NULL),
    CHECK (id_decideur_choix IS NULL OR id_decideur_choix <> id_createur)
);

CREATE TABLE da_ligne (
    id_da_ligne            SERIAL PRIMARY KEY,
    id_da                  INTEGER       NOT NULL,
    id_article             INTEGER       NOT NULL,
    id_type_demande        INTEGER       NOT NULL,       -- recopié : article et DA doivent être du même type
    quantite               NUMERIC(14,3) NOT NULL CHECK (quantite > 0),
    commentaire            VARCHAR(255),
    -- 2.1 / 2.2 : contrôle du stock par le magasinier ; la part servie par le stock n'est pas achetée
    quantite_depuis_stock  NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (quantite_depuis_stock >= 0),
    id_magasinier_verif    INTEGER REFERENCES responsable(id_responsable),
    date_verif_stock       TIMESTAMP,
    UNIQUE (id_da, id_article),
    UNIQUE (id_da_ligne, id_da),
    CHECK (quantite_depuis_stock <= quantite),
    FOREIGN KEY (id_da, id_type_demande)      REFERENCES demande_achat(id_da, id_type_demande) ON DELETE CASCADE,
    FOREIGN KEY (id_article, id_type_demande) REFERENCES article(id_article, id_type_demande)
);

-- ---------------------------------------------------------------------
-- 5. MODULE 2 : CONSULTATION DES FOURNISSEURS (pro-formas)
-- ---------------------------------------------------------------------
CREATE TABLE proforma (
    id_proforma            SERIAL PRIMARY KEY,
    id_da                  INTEGER     NOT NULL REFERENCES demande_achat(id_da) ON DELETE CASCADE,
    id_fournisseur         INTEGER     NOT NULL REFERENCES fournisseur(id_fournisseur),
    numero_proforma        VARCHAR(50),
    date_proforma          DATE        NOT NULL DEFAULT CURRENT_DATE,
    delai_livraison_jours  INTEGER     NOT NULL CHECK (delai_livraison_jours >= 0),
    delai_paiement_jours   INTEGER     NOT NULL CHECK (delai_paiement_jours >= 0),
    id_acheteur            INTEGER     NOT NULL REFERENCES responsable(id_responsable),
    UNIQUE (id_da, id_fournisseur),
    UNIQUE (id_proforma, id_da),
    UNIQUE (id_proforma, id_fournisseur)
);

CREATE TABLE proforma_ligne (
    id_proforma_ligne  SERIAL PRIMARY KEY,
    id_proforma        INTEGER       NOT NULL,
    id_da              INTEGER       NOT NULL,       -- la ligne de DA doit être de la même DA que le pro-forma
    id_da_ligne        INTEGER       NOT NULL,
    quantite           NUMERIC(14,3) NOT NULL CHECK (quantite > 0),
    prix_unitaire      NUMERIC(15,2) NOT NULL CHECK (prix_unitaire >= 0),
    UNIQUE (id_proforma, id_da_ligne),
    FOREIGN KEY (id_proforma, id_da) REFERENCES proforma(id_proforma, id_da) ON DELETE CASCADE,
    FOREIGN KEY (id_da_ligne, id_da) REFERENCES da_ligne(id_da_ligne, id_da)
);

-- Le choix (proposé / retenu) doit porter sur un pro-forma de la même DA
ALTER TABLE demande_achat
    ADD CONSTRAINT fk_da_proforma_propose FOREIGN KEY (id_proforma_propose, id_da) REFERENCES proforma(id_proforma, id_da),
    ADD CONSTRAINT fk_da_proforma_retenu  FOREIGN KEY (id_proforma_retenu,  id_da) REFERENCES proforma(id_proforma, id_da);

-- ---------------------------------------------------------------------
-- 6. MODULE 3 : VALIDATION ET APPROBATION
-- ---------------------------------------------------------------------
-- 3.1 : confirmation budgétaire par la finance
CREATE TABLE confirmation_budget (
    id_confirmation    SERIAL PRIMARY KEY,
    id_da              INTEGER       NOT NULL REFERENCES demande_achat(id_da) ON DELETE CASCADE,
    montant            NUMERIC(15,2) NOT NULL CHECK (montant >= 0),
    disponible         BOOLEAN       NOT NULL,
    id_responsable     INTEGER       NOT NULL REFERENCES responsable(id_responsable),   -- finance
    commentaire        VARCHAR(255),
    date_confirmation  TIMESTAMP     NOT NULL DEFAULT now()
);

-- Approbation d'une DA (choix du fournisseur). Le créateur est recopié pour que
-- la base elle-même interdise "créateur = approbateur".
CREATE TABLE approbation_da (
    id_approbation_da  SERIAL PRIMARY KEY,
    id_da              INTEGER      NOT NULL,
    id_createur        INTEGER      NOT NULL,
    niveau             INTEGER      NOT NULL REFERENCES niveau_approbation(niveau),
    id_approbateur     INTEGER      NOT NULL REFERENCES responsable(id_responsable),
    id_decision        INTEGER      NOT NULL REFERENCES decision(id_decision),
    motif              VARCHAR(255),
    date_decision      TIMESTAMP    NOT NULL DEFAULT now(),
    UNIQUE (id_da, niveau),
    FOREIGN KEY (id_da, id_createur) REFERENCES demande_achat(id_da, id_createur),
    CHECK (id_approbateur <> id_createur),
    CHECK (id_decision = 1 OR motif IS NOT NULL)          -- un rejet doit être motivé
);

-- ---------------------------------------------------------------------
-- 7. MODULE 4 : BON DE COMMANDE (BC) avec versions (avenants)
--    bc_ligne         = identité stable d'une ligne (les réceptions s'y rattachent)
--    bc_version       = une version du BC (v1, puis v2 par avenant...)
--    bc_ligne_version = quantité / prix / TVA de la ligne dans cette version
-- ---------------------------------------------------------------------
CREATE TABLE bon_commande (
    id_bc                  SERIAL PRIMARY KEY,
    numero                 VARCHAR(30) NOT NULL UNIQUE,
    id_da                  INTEGER     NOT NULL UNIQUE REFERENCES demande_achat(id_da),   -- un BC par DA
    id_fournisseur         INTEGER     NOT NULL,
    id_proforma            INTEGER     NOT NULL,
    id_acheteur            INTEGER     NOT NULL REFERENCES responsable(id_responsable),
    date_bc                DATE        NOT NULL DEFAULT CURRENT_DATE,
    delai_livraison_jours  INTEGER     CHECK (delai_livraison_jours >= 0),
    delai_paiement_jours   INTEGER     CHECK (delai_paiement_jours >= 0),
    conditions             VARCHAR(255),
    id_statut_bc           INTEGER     NOT NULL DEFAULT 1 REFERENCES statut_bc(id_statut_bc),
    version_courante       INTEGER     NOT NULL DEFAULT 0 CHECK (version_courante >= 0),   -- dernière version approuvée
    date_envoi             TIMESTAMP,
    UNIQUE (id_bc, id_fournisseur),
    FOREIGN KEY (id_proforma, id_fournisseur) REFERENCES proforma(id_proforma, id_fournisseur),
    -- tant que le BC n'est ni EN_PREPARATION (1) ni ANNULE (6), une version doit être approuvée
    CHECK (id_statut_bc IN (1, 6) OR version_courante >= 1)
);

CREATE TABLE bc_ligne (
    id_bc_ligne  SERIAL PRIMARY KEY,
    id_bc        INTEGER NOT NULL REFERENCES bon_commande(id_bc) ON DELETE CASCADE,
    id_da_ligne  INTEGER NOT NULL UNIQUE REFERENCES da_ligne(id_da_ligne),    -- 4.1 origine ligne par ligne
    id_article   INTEGER NOT NULL REFERENCES article(id_article),
    ligne_close  BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (id_bc_ligne, id_bc)
);

CREATE TABLE bc_version (
    id_bc_version         SERIAL PRIMARY KEY,
    id_bc                 INTEGER     NOT NULL REFERENCES bon_commande(id_bc) ON DELETE CASCADE,
    no_version            INTEGER     NOT NULL CHECK (no_version >= 1),
    motif_avenant         VARCHAR(255),
    id_createur           INTEGER     NOT NULL REFERENCES responsable(id_responsable),
    date_creation         TIMESTAMP   NOT NULL DEFAULT now(),
    id_statut_bc_version  INTEGER     NOT NULL DEFAULT 1 REFERENCES statut_bc_version(id_statut_bc_version),
    UNIQUE (id_bc, no_version),
    UNIQUE (id_bc_version, id_bc),
    UNIQUE (id_bc_version, id_createur)
);

CREATE TABLE bc_ligne_version (
    id_bc_version      INTEGER       NOT NULL,
    id_bc_ligne        INTEGER       NOT NULL,
    id_bc              INTEGER       NOT NULL,       -- version et ligne doivent être du même BC
    quantite           NUMERIC(14,3) NOT NULL CHECK (quantite >= 0),
    prix_unitaire      NUMERIC(15,2) NOT NULL CHECK (prix_unitaire >= 0),
    id_taux_tva        INTEGER       NOT NULL REFERENCES taux_tva(id_taux_tva),
    taux_tva_applique  NUMERIC(5,2)  NOT NULL CHECK (taux_tva_applique >= 0),     -- taux figé (historique)
    PRIMARY KEY (id_bc_version, id_bc_ligne),
    FOREIGN KEY (id_bc_version, id_bc) REFERENCES bc_version(id_bc_version, id_bc) ON DELETE CASCADE,
    FOREIGN KEY (id_bc_ligne, id_bc)   REFERENCES bc_ligne(id_bc_ligne, id_bc)
);

-- Approbation d'une version de BC (engagement) : même principe que approbation_da
CREATE TABLE approbation_bc (
    id_approbation_bc  SERIAL PRIMARY KEY,
    id_bc_version      INTEGER      NOT NULL,
    id_createur        INTEGER      NOT NULL,
    niveau             INTEGER      NOT NULL REFERENCES niveau_approbation(niveau),
    id_approbateur     INTEGER      NOT NULL REFERENCES responsable(id_responsable),
    id_decision        INTEGER      NOT NULL REFERENCES decision(id_decision),
    motif              VARCHAR(255),
    date_decision      TIMESTAMP    NOT NULL DEFAULT now(),
    UNIQUE (id_bc_version, niveau),
    FOREIGN KEY (id_bc_version, id_createur) REFERENCES bc_version(id_bc_version, id_createur),
    CHECK (id_approbateur <> id_createur),
    CHECK (id_decision = 1 OR motif IS NOT NULL)
);

-- ---------------------------------------------------------------------
-- 8. MODULES 5 et 6 : BON DE LIVRAISON (BL), BON DE RÉCEPTION (BR), RAL
-- ---------------------------------------------------------------------
CREATE TABLE bon_livraison (
    id_bl                  SERIAL PRIMARY KEY,
    id_bc                  INTEGER      NOT NULL REFERENCES bon_commande(id_bc),
    numero_bl_fournisseur  VARCHAR(50)  NOT NULL,
    date_livraison         DATE         NOT NULL DEFAULT CURRENT_DATE,
    nom_livreur            VARCHAR(100),
    UNIQUE (id_bc, numero_bl_fournisseur),
    UNIQUE (id_bl, id_bc)
);

CREATE TABLE bon_reception (
    id_br            SERIAL PRIMARY KEY,
    numero           VARCHAR(30) NOT NULL UNIQUE,
    id_bc            INTEGER     NOT NULL REFERENCES bon_commande(id_bc),
    id_bl            INTEGER     UNIQUE,
    id_magasinier    INTEGER     NOT NULL REFERENCES responsable(id_responsable),
    date_reception   DATE        NOT NULL DEFAULT CURRENT_DATE,
    id_statut_br     INTEGER     NOT NULL DEFAULT 1 REFERENCES statut_br(id_statut_br),
    date_validation  TIMESTAMP,
    UNIQUE (id_br, id_bc),
    FOREIGN KEY (id_bl, id_bc) REFERENCES bon_livraison(id_bl, id_bc),       -- le BL est celui du même BC
    CHECK (id_statut_br <> 2 OR date_validation IS NOT NULL)                 -- VALIDE (2) => date de validation
);

-- 5.2 : reçu / accepté / refusé (+ quarantaine = lot 40)
CREATE TABLE br_ligne (
    id_br_ligne      SERIAL PRIMARY KEY,
    id_br            INTEGER       NOT NULL,
    id_bc            INTEGER       NOT NULL,
    id_bc_ligne      INTEGER       NOT NULL,
    qte_recue        NUMERIC(14,3) NOT NULL CHECK (qte_recue >= 0),
    qte_acceptee     NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (qte_acceptee >= 0),
    qte_refusee      NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (qte_refusee >= 0),
    qte_quarantaine  NUMERIC(14,3) NOT NULL DEFAULT 0 CHECK (qte_quarantaine >= 0),
    commentaire      VARCHAR(255),
    UNIQUE (id_br, id_bc_ligne),
    CHECK (qte_recue = qte_acceptee + qte_refusee + qte_quarantaine),
    FOREIGN KEY (id_br, id_bc)        REFERENCES bon_reception(id_br, id_bc) ON DELETE CASCADE,
    FOREIGN KEY (id_bc_ligne, id_bc)  REFERENCES bc_ligne(id_bc_ligne, id_bc)
);

-- 5.3 : bouton « surplus de réceptionner » (demandé par le magasinier, accepté par l'achat)
CREATE TABLE surplus_reception (
    id_surplus        SERIAL PRIMARY KEY,
    id_bc_ligne       INTEGER       NOT NULL REFERENCES bc_ligne(id_bc_ligne),
    quantite          NUMERIC(14,3) NOT NULL CHECK (quantite > 0),
    id_statut_surplus INTEGER       NOT NULL DEFAULT 1 REFERENCES statut_surplus(id_statut_surplus),
    id_demandeur      INTEGER       NOT NULL REFERENCES responsable(id_responsable),     -- magasinier
    id_decideur       INTEGER       REFERENCES responsable(id_responsable),              -- achat
    motif             VARCHAR(255),
    date_demande      TIMESTAMP     NOT NULL DEFAULT now(),
    date_decision     TIMESTAMP,
    CHECK (id_statut_surplus = 1 OR id_decideur IS NOT NULL),
    CHECK (id_decideur IS NULL OR id_decideur <> id_demandeur)
);

-- 5.4 : bon de retour fournisseur (sortie tracée)
CREATE TABLE retour_fournisseur (
    id_retour              SERIAL PRIMARY KEY,
    numero                 VARCHAR(30)   NOT NULL UNIQUE,
    id_bc_ligne            INTEGER       NOT NULL REFERENCES bc_ligne(id_bc_ligne),
    id_br_ligne            INTEGER       REFERENCES br_ligne(id_br_ligne),
    quantite               NUMERIC(14,3) NOT NULL CHECK (quantite > 0),
    id_motif_retour        INTEGER       NOT NULL REFERENCES motif_retour(id_motif_retour),
    sortie_stock           BOOLEAN       NOT NULL DEFAULT FALSE,      -- TRUE si les articles étaient déjà entrés en stock
    id_statut_stock_source INTEGER       REFERENCES statut_stock(id_statut_stock),
    id_magasinier          INTEGER       NOT NULL REFERENCES responsable(id_responsable),
    date_retour            DATE          NOT NULL DEFAULT CURRENT_DATE,
    commentaire            VARCHAR(255),
    UNIQUE (id_retour, id_statut_stock_source),
    CHECK (NOT sortie_stock OR id_statut_stock_source IS NOT NULL)
);

-- Cas pratique 1 : réclamation (3 motifs) envoyée par email au fournisseur
CREATE TABLE reclamation (
    id_reclamation          SERIAL PRIMARY KEY,
    numero                  VARCHAR(30)   NOT NULL UNIQUE,
    id_bc                   INTEGER       NOT NULL,
    id_bc_ligne             INTEGER       NOT NULL,
    id_br_ligne             INTEGER       REFERENCES br_ligne(id_br_ligne),
    id_motif_reclamation    INTEGER       NOT NULL REFERENCES motif_reclamation(id_motif_reclamation),
    description             VARCHAR(255),
    quantite_concernee      NUMERIC(14,3) NOT NULL CHECK (quantite_concernee > 0),
    id_statut_reclamation   INTEGER       NOT NULL DEFAULT 1 REFERENCES statut_reclamation(id_statut_reclamation),
    email_destinataire      VARCHAR(150),
    date_envoi_email        TIMESTAMP,
    id_resolution           INTEGER       REFERENCES resolution_reclamation(id_resolution),
    id_createur             INTEGER       NOT NULL REFERENCES responsable(id_responsable),
    date_creation           TIMESTAMP     NOT NULL DEFAULT now(),
    FOREIGN KEY (id_bc_ligne, id_bc) REFERENCES bc_ligne(id_bc_ligne, id_bc),
    CHECK (id_statut_reclamation <> 3 OR id_resolution IS NOT NULL),     -- RESOLUE => résolution renseignée
    CHECK (id_statut_reclamation = 1 OR email_destinataire IS NOT NULL)
);

-- ---------------------------------------------------------------------
-- 9. STOCK (mouvements signés ; stock = somme des mouvements, calculée par requête)
--    LOT_40 = lot à part, non disponible (cas pratique 3)
-- ---------------------------------------------------------------------
CREATE TABLE mouvement_stock (
    id_mouvement       SERIAL PRIMARY KEY,
    id_article         INTEGER       NOT NULL REFERENCES article(id_article),
    id_type_mouvement  INTEGER       NOT NULL REFERENCES type_mouvement(id_type_mouvement),
    id_statut_stock    INTEGER       NOT NULL REFERENCES statut_stock(id_statut_stock),
    quantite           NUMERIC(14,3) NOT NULL CHECK (quantite <> 0),         -- + entrée, - sortie
    -- origine du mouvement (une seule renseignée selon le type)
    id_br_ligne        INTEGER       REFERENCES br_ligne(id_br_ligne),
    id_da_ligne        INTEGER       REFERENCES da_ligne(id_da_ligne),
    id_retour          INTEGER       REFERENCES retour_fournisseur(id_retour),
    id_responsable     INTEGER       REFERENCES responsable(id_responsable),
    date_mouvement     TIMESTAMP     NOT NULL DEFAULT now(),
    commentaire        VARCHAR(255),
    -- une ligne de réception n'alimente le stock qu'UNE fois par statut de stock
    UNIQUE (id_br_ligne, id_statut_stock),
    CHECK ((id_br_ligne IS NOT NULL)::int + (id_da_ligne IS NOT NULL)::int + (id_retour IS NOT NULL)::int <= 1)
);

-- ---------------------------------------------------------------------
-- 10. MODULE 7 : FACTURE FOURNISSEUR ET RAPPROCHEMENT À 3 PIÈCES
--     Les montants (HT, TVA, TTC), le facturable et les écarts se calculent par requête.
-- ---------------------------------------------------------------------
CREATE TABLE facture_fournisseur (
    id_facture                 SERIAL PRIMARY KEY,
    numero_interne             VARCHAR(30)  NOT NULL UNIQUE,
    numero_facture             VARCHAR(50)  NOT NULL,                    -- numéro porté par la facture du fournisseur
    id_fournisseur             INTEGER      NOT NULL,
    id_bc                      INTEGER      NOT NULL,
    date_facture               DATE         NOT NULL,
    date_echeance              DATE,
    id_comptable               INTEGER      NOT NULL REFERENCES responsable(id_responsable),
    id_statut_rapprochement    INTEGER      NOT NULL DEFAULT 1 REFERENCES statut_rapprochement(id_statut_rapprochement),
    motif_blocage              VARCHAR(255),
    id_resp_exception          INTEGER      REFERENCES responsable(id_responsable),
    motif_exception            VARCHAR(255),
    id_statut_paiement         INTEGER      NOT NULL DEFAULT 1 REFERENCES statut_paiement(id_statut_paiement),
    annulee                    BOOLEAN      NOT NULL DEFAULT FALSE,
    UNIQUE (id_fournisseur, numero_facture),                             -- pas de doublon de facture fournisseur
    UNIQUE (id_facture, id_bc),
    UNIQUE (id_facture, id_fournisseur),
    FOREIGN KEY (id_bc, id_fournisseur) REFERENCES bon_commande(id_bc, id_fournisseur),
    -- BLOQUEE (3) => motif ; EXCEPTION (4) => responsable et motif de l'exception
    CHECK (id_statut_rapprochement <> 3 OR motif_blocage IS NOT NULL),
    CHECK (id_statut_rapprochement <> 4 OR (id_resp_exception IS NOT NULL AND motif_exception IS NOT NULL))
);

CREATE TABLE facture_ligne (
    id_facture_ligne   SERIAL PRIMARY KEY,
    id_facture         INTEGER       NOT NULL,
    id_bc              INTEGER       NOT NULL,
    id_bc_ligne        INTEGER       NOT NULL,
    quantite_facturee  NUMERIC(14,3) NOT NULL CHECK (quantite_facturee > 0),
    prix_unitaire      NUMERIC(15,2) NOT NULL CHECK (prix_unitaire >= 0),
    id_taux_tva        INTEGER       NOT NULL REFERENCES taux_tva(id_taux_tva),
    taux_tva_applique  NUMERIC(5,2)  NOT NULL CHECK (taux_tva_applique >= 0),
    UNIQUE (id_facture, id_bc_ligne),
    FOREIGN KEY (id_facture, id_bc)   REFERENCES facture_fournisseur(id_facture, id_bc) ON DELETE CASCADE,
    FOREIGN KEY (id_bc_ligne, id_bc)  REFERENCES bc_ligne(id_bc_ligne, id_bc)           -- la ligne est celle du BC de la facture
);

-- ---------------------------------------------------------------------
-- 11. MODULE 8 : PAIEMENT (validation du rapprochement ≠ règlement)
-- ---------------------------------------------------------------------
CREATE TABLE paiement (
    id_paiement      SERIAL PRIMARY KEY,
    numero           VARCHAR(30)   NOT NULL UNIQUE,
    id_fournisseur   INTEGER       NOT NULL REFERENCES fournisseur(id_fournisseur),
    date_paiement    DATE          NOT NULL DEFAULT CURRENT_DATE,
    montant          NUMERIC(15,2) NOT NULL CHECK (montant > 0),
    id_mode_paiement INTEGER       NOT NULL REFERENCES mode_paiement(id_mode_paiement),
    reference        VARCHAR(80),
    id_responsable   INTEGER       NOT NULL REFERENCES responsable(id_responsable),      -- finance
    UNIQUE (id_paiement, id_fournisseur)
);

-- 8.2 : un paiement peut être partiel et réparti sur plusieurs factures du même fournisseur
CREATE TABLE paiement_facture (
    id_paiement      INTEGER       NOT NULL,
    id_facture       INTEGER       NOT NULL,
    id_fournisseur   INTEGER       NOT NULL,
    montant_affecte  NUMERIC(15,2) NOT NULL CHECK (montant_affecte > 0),
    PRIMARY KEY (id_paiement, id_facture),
    FOREIGN KEY (id_paiement, id_fournisseur) REFERENCES paiement(id_paiement, id_fournisseur) ON DELETE CASCADE,
    FOREIGN KEY (id_facture, id_fournisseur)  REFERENCES facture_fournisseur(id_facture, id_fournisseur)
);

-- 8.4 : avoir fournisseur
CREATE TABLE avoir_fournisseur (
    id_avoir           SERIAL PRIMARY KEY,
    numero             VARCHAR(30)   NOT NULL UNIQUE,
    id_fournisseur     INTEGER       NOT NULL REFERENCES fournisseur(id_fournisseur),
    id_facture         INTEGER       REFERENCES facture_fournisseur(id_facture),
    id_reclamation     INTEGER       REFERENCES reclamation(id_reclamation),
    montant_ht         NUMERIC(15,2) NOT NULL CHECK (montant_ht > 0),
    id_taux_tva        INTEGER       NOT NULL REFERENCES taux_tva(id_taux_tva),
    taux_tva_applique  NUMERIC(5,2)  NOT NULL CHECK (taux_tva_applique >= 0),
    date_avoir         DATE          NOT NULL DEFAULT CURRENT_DATE,
    motif              VARCHAR(255)
);

-- ---------------------------------------------------------------------
-- 12. DONNÉES DE RÉFÉRENCE (à adapter à l'entreprise)
-- ---------------------------------------------------------------------
INSERT INTO unite_mesure (code, libelle) VALUES
    ('PCE', 'Pièce'), ('KG', 'Kilogramme'), ('T', 'Tonne'), ('L', 'Litre');

INSERT INTO taux_tva (libelle, taux, date_debut) VALUES ('TVA 20 %', 20.00, '2010-01-01');

INSERT INTO parametre_consultation (nb_min_fournisseurs, seuil_ecart_prix_pct, seuil_ecart_delai_livraison_j, seuil_ecart_delai_paiement_j)
VALUES (3, 10, 5, 15);

INSERT INTO tolerance_facture (tolerance_prix_pct, tolerance_qte_pct) VALUES (0, 0);

INSERT INTO parametre_approbation (cumulatif) VALUES (TRUE);

-- Seuils de l'exemple du document : N1 <= 1 000 000 Ar ; N2 <= 5 000 000 Ar ; N3 au-delà.
-- Le rôle exigé par niveau est une proposition : à adapter.
INSERT INTO niveau_approbation (niveau, libelle, montant_max, id_role) VALUES
    (1, 'N1', 1000000, (SELECT id_role FROM role WHERE libelle = 'Manager'            ORDER BY id_role LIMIT 1)),
    (2, 'N2', 5000000, (SELECT id_role FROM role WHERE libelle = 'Directeur'          ORDER BY id_role LIMIT 1)),
    (3, 'N3', NULL,    (SELECT id_role FROM role WHERE libelle = 'Direction générale' ORDER BY id_role LIMIT 1));
