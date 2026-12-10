# Tester le module 8 — Paiement fournisseur

Le module de paiement utilise les tables existantes du schéma `db/achat/achat_schema.sql`. Il n’ajoute ni colonne ni donnée de démonstration. Les factures doivent déjà avoir été créées par les étapes précédentes du processus.

## Préparer une facture payable

1. Initialiser la base GRH, puis exécuter `db/achat/achat_schema.sql` si ce schéma n’est pas encore installé.
2. Alimenter le processus achat jusqu’au module 7 : créer une DA, la traiter, créer et approuver le BC, valider la réception, puis enregistrer et rapprocher la facture.
3. Pour être payable, la facture doit être non annulée, avoir le rapprochement `CONFORME` (ou `EXCEPTION` motivée) et le statut paiement `A_PAYER` ou `PARTIELLEMENT_PAYEE`. La facture doit avoir au moins une ligne, car son TTC est calculé à partir de `facture_ligne`.
4. Le schéma ne fournit pas de compte FINANCE prêt à l’emploi. Utiliser un compte `responsable` que l’authentification de l’application expose avec le type de session `FINANCE`.

Si les modules 1 à 7 n’ont pas encore d’écrans déployés, les données correspondantes doivent être créées par leurs modules ou par un script de préparation de base séparé. Le module paiement ne fabrique pas de fausses factures acceptées.

## Parcours de test (paiement partiel puis solde)

1. **Comptabilité / module 7** : enregistrer une facture fournisseur, la rapprocher avec succès et vérifier son statut `A_PAYER`. Pour l’exemple du processus, le TTC de la facture est 660 000 Ar.
2. **Finance** : se connecter avec le compte de type `FINANCE`, puis ouvrir **Processus achat → Paiements fournisseurs** dans le menu, ou directement `/finance/achats/paiements`.
3. Repérer cette facture dans « Enregistrer un règlement ». Saisir la date, le mode de paiement et une référence facultative. Saisir `300000.00` dans « À régler maintenant », puis enregistrer.
4. Vérifier le message de succès : le paiement est conservé avec son numéro, le fournisseur, le mode, la référence et l’utilisateur Finance. La facture affiche un montant réglé de 300 000 Ar, un solde de 360 000 Ar et le statut `PARTIELLEMENT_PAYEE`.
5. **Finance** : saisir ensuite `360000.00` pour la même facture et enregistrer. Le solde doit passer à zéro et le statut à `SOLDEE`.

## Contrôles à essayer

- Saisir plus que le solde restant : le paiement est refusé et rien n’est enregistré.
- Saisir un montant sur une facture `BLOQUEE`, `A_RAPPROCHER` ou annulée : elle n’apparaît pas dans la liste et une soumission altérée est refusée côté serveur.
- Sélectionner des factures de fournisseurs différents dans un paiement : le paiement est refusé.
- Affecter un montant à deux factures du même fournisseur : un seul paiement est enregistré et son total est la somme des affectations.
- Se connecter avec un rôle autre que `FINANCE` : les URL `/finance/...` sont refusées par l’intercepteur d’authentification.

## Vérifications SQL en lecture seule

Remplacer `:id_facture` par l’identifiant obtenu dans `facture_fournisseur`.

```sql
SELECT f.id_facture, f.numero_interne, sr.libelle AS rapprochement,
       sp.libelle AS statut_paiement, tot.ttc,
       COALESCE(paye.montant_regle, 0) AS montant_regle,
       tot.ttc - COALESCE(paye.montant_regle, 0) AS solde
FROM facture_fournisseur f
JOIN statut_rapprochement sr ON sr.id_statut_rapprochement = f.id_statut_rapprochement
JOIN statut_paiement sp ON sp.id_statut_paiement = f.id_statut_paiement
JOIN LATERAL (
    SELECT ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) AS ttc
    FROM facture_ligne fl WHERE fl.id_facture = f.id_facture
) tot ON TRUE
LEFT JOIN LATERAL (
    SELECT SUM(pf.montant_affecte) AS montant_regle
    FROM paiement_facture pf WHERE pf.id_facture = f.id_facture
) paye ON TRUE
WHERE f.id_facture = :id_facture;

SELECT p.numero, p.date_paiement, p.montant, m.libelle AS mode,
       pf.id_facture, pf.montant_affecte, r.email AS finance
FROM paiement p
JOIN paiement_facture pf ON pf.id_paiement = p.id_paiement
JOIN mode_paiement m ON m.id_mode_paiement = p.id_mode_paiement
JOIN responsable r ON r.id_responsable = p.id_responsable
WHERE pf.id_facture = :id_facture
ORDER BY p.date_paiement, p.id_paiement;
```
