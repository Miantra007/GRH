# Modules 3 et 4 du processus achat

Ce document récapitule l’implémentation des modules 3 (validation et approbation) et 4 (bon de commande), réalisée à partir de `db/achat/achat_schema.sql` et du processus décrit dans `PROCESSUS_ACHAT_complet.docx`.

Les modules 1 et 2 sont déjà présents dans le projet. Le module 3 réutilise les demandes et pro-formas existants ; le module 4 réutilise les décisions et le fournisseur retenu par le module 3.

## Module 3 — Validation et approbation

### Fonctions ajoutées

- Espace de validation qui liste les demandes soumises avec au moins trois pro-formas.
- Confirmation budgétaire par la Finance : montant plafond, disponibilité et commentaire. Chaque confirmation est historisée.
- Choix du fournisseur par la Direction générale parmi les pro-formas de la DA. Le serveur vérifie que l’offre appartient bien à la demande et que son total ne dépasse pas le plafond confirmé.
- Approbation ou rejet avec historique horodaté et motif obligatoire en cas de rejet.
- Niveaux requis calculés depuis `niveau_approbation`, selon le total de l’offre retenue et le mode cumulatif défini dans `parametre_approbation`.
- Écran DG de configuration des plafonds et du mode cumulatif. Les plafonds doivent être croissants et le dernier niveau doit rester sans plafond.
- Contrôles serveur : rôle de l’approbateur vérifié par rapport au rôle configuré pour le niveau, créateur exclu du choix et des approbations, demande soumise et fournisseur retenu requis.
- Après la dernière approbation, la DA passe à `APPROUVE`. Un rejet la fait passer à `REJETE`.

### Tables utilisées

`confirmation_budget`, `approbation_da`, `niveau_approbation`, `parametre_approbation`, `decision`, `demande_achat`, `proforma` et les tables de rôles/statuts associées.

### Pages

- `/achat/validation` : demandes à valider.
- `/achat/validation/{id}` : offres, confirmation budgétaire, choix DG et décisions.
- `/achat/validation/parametres` : seuils et mode cumulatif, accessible à la Direction générale.

## Module 4 — Bon de commande

### Fonctions ajoutées

- Création d’un BC uniquement à partir d’une DA approuvée qui a un fournisseur retenu.
- Génération du numéro `BC-AAAA-NNNNN` et création des lignes avec lien vers les lignes de DA d’origine.
- Copie dans la version 1 des quantités et prix convenus du pro-forma retenu ; taux de TVA applicable figé sur les lignes pour préserver l’historique.
- Statut initial du BC `EN_PREPARATION` et de sa version `BROUILLON`. La DA passe à `COMMANDÉ` à la création du BC.
- Soumission de chaque version à approbation, décisions historisées et contrôlées selon les mêmes seuils, rôles et règles cumulatives que le module 3.
- Après approbation complète, mise à jour de la version courante et possibilité d’envoyer le BC au fournisseur ; le statut devient `ENVOYE`.
- Création d’un avenant sur un BC envoyé : motif obligatoire, nouvelle version, conservation de la version précédente et nouvelle approbation. Une seule version brouillon ou en cours d’approbation est permise à la fois.
- Contrôles serveur sur le créateur, l’acheteur responsable, les rôles, les transitions de statut et les motifs de rejet.
- La création ou l’approbation du BC ne génère aucun mouvement de stock. Le stock reste du ressort des modules de réception.

### Tables utilisées

`bon_commande`, `bc_ligne`, `bc_version`, `bc_ligne_version`, `approbation_bc`, `taux_tva`, `statut_bc`, `statut_bc_version`, ainsi que les tables DA, fournisseur, pro-forma et approbation.

### Pages

- `/achat/commandes` : liste des BC.
- `/achat/commandes/nouveau` : création à partir d’une DA approuvée.
- `/achat/commandes/{id}` : détail, versions et envoi au fournisseur.
- `/achat/commandes/{id}/avenant` : préparation d’une nouvelle version.
- `/achat/commandes/version/{id}` : consultation, soumission et approbation d’une version.

## Principaux fichiers

- `src/main/java/mg/grh/service/achat/ValidationAchatService.java` : règles métier du module 3.
- `src/main/java/mg/grh/controller/web/AchatValidationWebController.java` et `src/main/resources/templates/achat/validation/` : pages du module 3.
- `src/main/java/mg/grh/service/achat/BonCommandeService.java` : règles métier du module 4.
- `src/main/java/mg/grh/controller/web/AchatBonCommandeWebController.java` et `src/main/resources/templates/achat/commandes/` : pages du module 4.
- `src/main/java/mg/grh/model/achat/` et `src/main/java/mg/grh/repository/achat/` : correspondances JPA et accès aux tables SQL des deux modules.
- `src/main/resources/templates/header.html` : liens de navigation selon les rôles.

## Base de données

Aucune nouvelle table n’a été ajoutée au schéma : les correspondances ciblent les tables déjà définies dans `db/achat/achat_schema.sql`. La base doit avoir été initialisée avec ce schéma, notamment ses statuts de DA/BC/version, ses niveaux d’approbation, ses rôles et au moins un taux de TVA applicable à la date de création du BC.

## Branches et fusion vers `dev`

Les branches sont locales et ont été créées depuis `dev` :

1. `feature/module-3-validation` contient le module 3.
2. `feature/module-4-bon-commande` est basée sur `feature/module-3-validation` et contient le module 4 ainsi que ce récapitulatif.

Fusionner d’abord `feature/module-3-validation` dans `dev`, puis `feature/module-4-bon-commande` dans `dev`. La seconde branche inclut l’historique de la première.

## Vérification effectuée

La compilation Java a été lancée avec Maven (`mvn -q -DskipTests compile`) et s’est terminée sans erreur. Les tests n’ont pas été lancés.
