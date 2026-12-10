-- Changements additionnels du module facture/paiement.
-- À exécuter après db/achat/achat_schema.sql sur une nouvelle base,
-- ou après une sauvegarde sur une base achat existante.
ALTER TABLE facture_fournisseur
    ALTER COLUMN id_comptable DROP NOT NULL;

ALTER TABLE facture_fournisseur
    ADD COLUMN IF NOT EXISTS document_path VARCHAR(500);

ALTER TABLE paiement
    ADD COLUMN IF NOT EXISTS justificatif_path VARCHAR(500);

ALTER TABLE avoir_fournisseur
    ADD COLUMN IF NOT EXISTS id_responsable INTEGER REFERENCES responsable(id_responsable),
    ADD COLUMN IF NOT EXISTS document_path VARCHAR(500);

-- Renforce les colonnes après migration d'une base existante. Les anciennes lignes
-- restent NULL si elles n'ont pas de justificatif historique.
ALTER TABLE paiement
    ALTER COLUMN justificatif_path DROP NOT NULL;
