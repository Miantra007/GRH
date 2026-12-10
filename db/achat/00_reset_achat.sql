-- =====================================================================
-- ACHAT : remise à zéro des tables du module achat.
--
-- À exécuter AVANT schema_achat_final_postgresql.sql, sur une base GRH
-- existante. Le schéma final utilise « CREATE TABLE IF NOT EXISTS » :
-- si les tables de l'ancien module achat (scripts supprimés depuis) sont encore là, il ne
-- les recrée pas et l'application ne fonctionne pas.
--
-- Ce script ne touche PAS aux tables GRH (role, responsable, departement,
-- statut_employe, notification, ...). Il supprime :
--   1. les tables de l'ancien module achat, si la base les contient encore ;
--   2. les tables du schéma final (pour pouvoir relancer le test à zéro).
--
--   psql -h localhost -U postgres -d grh -f db/achat/00_reset_achat.sql
-- =====================================================================

-- 1. Ancien schéma achat --------------------------------------------------
DROP TABLE IF EXISTS
    paiement_facture, paiement, avoir_fournisseur, facture_ligne, facture_fournisseur,
    mouvement_stock, reclamation, retour_fournisseur, surplus_reception, br_ligne,
    bon_reception, bon_livraison, approbation_bc, bc_ligne_version, bc_version, bc_ligne,
    bon_commande, approbation_da, confirmation_budget, proforma_ligne, proforma, da_ligne,
    demande_achat, parametre_approbation, niveau_approbation, tolerance_facture,
    parametre_consultation, fournisseur, budget, centre_cout, article, taux_tva,
    unite_mesure, mode_paiement, motif_retour, resolution_reclamation, statut_reclamation,
    motif_reclamation, statut_surplus, type_mouvement, statut_stock, statut_paiement,
    statut_rapprochement, statut_br, statut_bc_version, statut_bc, decision, statut_da,
    priorite_choix, type_demande
CASCADE;

-- 2. Schéma final (schema_achat_final_postgresql.sql) ---------------------
DROP TABLE IF EXISTS
    notification_achat, historique_achat, paiement_facture, paiement, avoir_fournisseur,
    facture_ligne, facture_fournisseur, bon_retour_ligne, bon_retour, reponse_reclamation,
    reclamation_piece, reclamation, surplus_reception, br_ligne, bon_reception, bon_livraison,
    confirmation_commande, bc_ligne, bon_commande, decision_achat, resultat_comparaison,
    evaluation_devis, analyse_comparative_critere, analyse_comparative, seuil_critere,
    critere_comparaison, devis_ligne, devis_fournisseur, consultation_fournisseur,
    consultation, mouvement_stock, validation_da, da_ligne, demande_achat, budget,
    centre_cout, article,
    ref_paiement_mode_paiement, ref_facture_fournisseur_statut_controle,
    ref_bon_retour_ligne_motif, ref_bon_retour_statut, ref_reponse_reclamation_statut_decision,
    ref_reponse_reclamation_solution_proposee, ref_reclamation_statut,
    ref_reclamation_solution_demandee, ref_reclamation_type_reclamation,
    ref_surplus_reception_statut, ref_bon_reception_statut, ref_confirmation_commande_decision,
    ref_bon_commande_statut, ref_decision_achat_decision, ref_resultat_comparaison_statut_seuils,
    ref_analyse_comparative_statut, ref_seuil_critere_unite, ref_consultation_fournisseur_statut,
    ref_consultation_statut, ref_mouvement_stock_statut_stock, ref_mouvement_stock_signe,
    ref_mouvement_stock_type_mouvement, ref_validation_da_decision, ref_demande_achat_statut,
    ref_demande_achat_priorite
CASCADE;

-- 3. Colonne et contraintes de l'ancien module achat sur departement :
--    le schéma final n'en a pas besoin (le service achat = département « Achat »).
ALTER TABLE departement DROP CONSTRAINT IF EXISTS dept_directeur_distinct;
DROP INDEX IF EXISTS ux_departement_service_achat;
ALTER TABLE departement DROP COLUMN IF EXISTS est_service_achat;
