# Modules 6 et 7 du processus achat

Ce document récapitule l’implémentation des modules 6 (bon de livraison et reste à livrer) et 7 (facture et
rapprochement à 3 pièces), réalisée à partir de `db/achat/achat_schema.sql` et du processus décrit dans
`PROCESSUS_ACHAT_complet.docx`.

Les modules 1 à 4 étaient déjà présents dans `dev`. Le module 6 part des BC envoyés au fournisseur par le module 4 ;
le module 7 compare le BC du module 4 aux réceptions acceptées du module 6.

## Module 6 — Bon de livraison (BL) et reste à livrer (RAL)

### Fonctions ajoutées

- Enregistrement du BL remis par le livreur à l’arrivée : numéro du fournisseur, date de livraison, nom du livreur.
  Le numéro de BL est unique par BC, et la date ne peut pas être dans le futur.
- Création du bon de réception correspondant au BL, sur les lignes du BC. Le BL vaut bon de réception sur la qualité
  et la quantité : les deux sont saisis d’un seul geste et rattachés l’un à l’autre.
- Saisie par ligne des quantités reçue, acceptée, refusée et en quarantaine. La contrainte du schéma
  (reçu = accepté + refusé + quarantaine) est vérifiée côté serveur avant l’écriture.
- Calcul du RAL : quantité commandée dans la version courante du BC − cumul accepté sur les réceptions **validées**.
  En livraison partielle, la ligne de commande reste ouverte et le RAL est affiché par ligne et en total.
- Chaque nouvelle livraison crée un nouveau bon de réception sur la même ligne de commande ; une ligne de commande
  peut donc porter plusieurs réceptions.
- Réception créée en BROUILLON, puis validée : le stock n’augmente qu’à la validation, une seule fois, et seulement
  de la quantité acceptée. La quantité en quarantaine entre en « lot 40 », à part et non disponible.
- Clôture automatique des lignes dont le cumul accepté atteint la quantité commandée ; le BC passe à `PARTIEL`
  tant qu’il reste du RAL, puis à `RECU` quand toutes ses lignes sont soldées.
- Contrôles serveur : BC obligatoirement `ENVOYE` ou `PARTIEL`, quantités non négatives, pas de ligne saisie deux fois,
  ligne appartenant bien au BC, réception validée ou annulée seulement par le magasinier qui l’a saisie.
- Le cumul accepté ne peut jamais dépasser la quantité commandée. Un dépassement est refusé avec un message qui oriente
  vers le refus, la quarantaine ou un surplus de réception validé par l’achat (tâche 5.3, hors de ces deux modules).
  Le contrôle est rejoué à la validation, pour le cas où une autre réception aurait été validée entre-temps.

### Tables utilisées

`bon_livraison`, `bon_reception`, `br_ligne`, `statut_br`, `mouvement_stock`, `statut_stock`, `type_mouvement`,
`bc_ligne`, `bc_version`, `bc_ligne_version`, `bon_commande`, `statut_bc`.

### Pages

- `/achat/receptions` : réceptions enregistrées et BC en cours de livraison.
- `/achat/receptions/commande/{bcId}` : reste à livrer du BC, ligne par ligne, avec ses BL et ses BR.
- `/achat/receptions/commande/{bcId}/nouveau` : saisie du BL et du contrôle qualité / quantité.
- `/achat/receptions/{brId}` : détail d’une réception, validation ou annulation.

## Module 7 — Facture fournisseur et rapprochement à 3 pièces

### Fonctions ajoutées

- Enregistrement de la facture fournisseur par la comptabilité, rattachée à un BC qui a au moins une réception validée.
  Prix et taux de TVA pré-remplis depuis la version courante du BC, puis figés sur la ligne pour l’historique.
- Refus des doublons : une même paire (fournisseur, numéro de facture) ne peut être enregistrée qu’une fois, et les
  quantités déjà facturées par les autres factures du BC sont déduites du facturable.
- Rapprochement à 3 pièces ligne par ligne : BC (commande demandée), réception acceptée (commande arrivée) et facture.
  Le facturable d’une ligne est le cumul accepté en réception, moins ce que les autres factures consomment déjà.
- Tolérances de prix et de quantité configurables. Au-delà de la tolérance, la facture est bloquée ; le motif précise
  l’article, l’écart constaté et la tolérance appliquée.
- Règle d’or : facture non conforme → paiement bloqué. Le statut passe à `BLOQUEE` et le motif est conservé.
- Calcul HT, TVA et TTC sur la part facturable uniquement, avec les taux historisés de la ligne. La part hors tolérance
  est présentée séparément, par ligne et en total.
- Résolution du litige par la finance : exception motivée (statut `EXCEPTION`, la facture redevient payable) ou rejet de
  la facture au fournisseur (facture annulée, la quantité redevient facturable pour une facture corrigée).
- Contrôles serveur : date de facture non future, échéance postérieure à la facture, au moins une ligne facturée avec une
  quantité strictement positive, ligne appartenant au BC, pas de ligne facturée deux fois, exception autorisée par un
  acteur différent du comptable qui a saisi la facture, rapprochement non rejouable après un règlement ou une exception.

### Tables utilisées

`facture_fournisseur`, `facture_ligne`, `tolerance_facture`, `statut_rapprochement`, `statut_paiement`, `taux_tva`,
`br_ligne`, `bon_reception`, `bc_ligne`, `bc_version`, `bc_ligne_version`, `bon_commande`.

### Pages

- `/achat/factures` : liste des factures, statut de rapprochement et de paiement, tolérances en vigueur.
- `/achat/factures/nouveau` : saisie d’une facture sur un BC réceptionné, avec les quantités facturables.
- `/achat/factures/{id}` : rapprochement ligne par ligne, montants HT / TVA / TTC, part bloquée, décisions.
- `/achat/factures/parametres` : tolérances de prix et de quantité (finance et direction générale).

### Exemple du document, vérifié par les tests

BC de 100, 55 acceptées en réception, facture de 60 à 10 000 Ar, TVA 20 %, tolérances nulles :
5 unités en trop (50 000 Ar HT) bloquées, facturable 55 × 10 000 = 550 000 Ar HT, TVA 110 000 Ar, TTC 660 000 Ar,
facture non conforme donc paiement bloqué.

## Rôles

Le schéma ajoute le rôle `Comptable`, qui n’était pas encore reconnu à la connexion. `AuthService` le traduit maintenant
en type de session `COMPTABLE`, dont la page d’accueil est `/achat/factures`.

Acteurs par écran : magasinier pour les réceptions ; comptable pour la saisie des factures ; finance pour les
tolérances, les exceptions et les rejets ; acheteur, directeur et direction générale en consultation.

## Principaux fichiers

- `src/main/java/mg/grh/service/achat/ReceptionLivraisonService.java` : règles métier du module 6.
- `src/main/java/mg/grh/controller/web/achat/AchatReceptionWebController.java` et
  `src/main/resources/templates/achat/receptions/` : pages du module 6.
- `src/main/java/mg/grh/service/achat/FactureAchatService.java` : règles métier du module 7.
- `src/main/java/mg/grh/controller/web/achat/AchatFactureWebController.java` et
  `src/main/resources/templates/achat/factures/` : pages du module 7.
- `src/main/java/mg/grh/model/achat/` et `src/main/java/mg/grh/repository/achat/` : correspondances JPA des tables
  `bon_livraison`, `bon_reception`, `br_ligne`, `facture_fournisseur`, `facture_ligne`, `tolerance_facture` et leurs statuts.
- `src/main/resources/templates/header.html` : liens de navigation selon les rôles, dont le nouveau bloc Comptable.
- `src/test/java/mg/grh/ResteALivrerTest.java` et `src/test/java/mg/grh/RapprochementFactureTest.java` : tests
- `src/test/java/mg/grh/AdvicePorteeTest.java` : garde-fou sur la portee de `WebBindingAdvice`.

## Organisation des packages

Les six controleurs du processus achat sont regroupes dans `mg.grh.controller.web.achat`, comme les
correspondances JPA dans `model.achat`, les DTO dans `dto.achat`, les repositories dans `repository.achat` et les
services dans `service.achat`.

Le sous-package est volontairement place **sous** `controller.web`, et non dans un `controller.achat` parallele :
`WebBindingAdvice` est declare sur `basePackages = "mg.grh.controller.web"` et transforme les chaines vides des
formulaires en `null`, ce qui evite de violer les CHECK de la base. Un package `controller.achat` sortirait de sa
portee et casserait silencieusement la liaison des formulaires achat. `AdvicePorteeTest` verrouille ce point.

## Base de données

Aucune nouvelle table n’a été ajoutée : les correspondances ciblent les tables déjà définies dans
`db/achat/achat_schema.sql`, y compris sa ligne `tolerance_facture` par défaut (tolérances à 0) et ses statuts
`statut_br`, `statut_rapprochement`, `statut_paiement`, `statut_stock` et `type_mouvement`.

Le champ `id_br_ligne` de `mouvement_stock`, déjà présent dans le schéma, est désormais mappé : c’est lui qui garantit,
avec la contrainte `UNIQUE (id_br_ligne, id_statut_stock)`, qu’une ligne de réception n’alimente le stock qu’une fois
par statut de stock.

## Corrections apportées aux modules 1 et 4

Trois défauts bloquaient la création d’une DA puis d’un BC, et donc toute réception et toute facture. Ils ont été
corrigés pour que les modules 6 et 7 soient utilisables :

1. `DemandeAchatService` et `BonCommandeService` posaient un numéro provisoire `"TMP-" + UUID` de 40 caractères dans les
   colonnes `demande_achat.numero` et `bon_commande.numero`, déclarées en `VARCHAR(30)`. L’UUID est maintenant tronqué.
2. `BonCommandeService` cherchait le statut de DA `"COMMANDÉ"` alors que le schéma insère `'COMMANDE'`, sans accent :
   la création d’un BC échouait sur « Statut DA COMMANDÉ non initialisé ».

## Vérification effectuée

- Compilation : `mvn -DskipTests clean compile`, sans erreur.
- Tests : `mvn clean test`, 12 tests au vert, dont 9 nouveaux sur le RAL et le rapprochement à 3 pièces.
- Démarrage du contexte Spring vérifié ponctuellement : le câblage des services, contrôleurs et repositories et la
  dérivation de toutes les requêtes (noms de méthodes et JPQL) sont valides.
- Structure des 8 nouvelles vues Thymeleaf et du `header.html` modifié contrôlée (balises équilibrées).
- Les écrans n’ont pas pu être parcourus dans le navigateur : la base `grh` n’était pas accessible depuis cet
  environnement (authentification `postgres` refusée).

## Facture fournisseur et paiement — compléments

- Depuis son BC envoyé, le fournisseur peut transmettre sa facture officielle et son PDF original, avec les lignes,
  quantités, prix, taux de TVA et dates. Le numéro est contrôlé contre les doublons fournisseur.
- Une facture fournisseur peut être transmise avant la réception. Elle reste `A_RAPPROCHER` et le paiement demeure
  impossible jusqu’à l’existence d’un BR validé lié à son BL. Le rapprochement affiche aussi les BR/BL rattachés au BC.
- Le taux de TVA est figé sur chaque ligne, doit être en vigueur à la date de facture et est comparé au taux du BC.
  Un écart de taux bloque le rapprochement. La facture originale peut aussi être jointe par le Comptable.
- Le paiement est réservé au rôle Finance (`/achat/paiements`). Il reste partiel ou complet, ne prend que les factures
  `CONFORME` ou passées en exception motivée, conserve son justificatif et met à jour `A_PAYER`,
  `PARTIELLEMENT_PAYEE` ou `SOLDEE`.
- Les avoirs émis par le fournisseur sont enregistrés par Finance avec leur PDF, HT, TVA, date et motif. Le TTC de
  l'avoir diminue le solde à payer ; le système refuse un avoir qui dépasserait ce solde.
- Contrôleur déplacé vers `mg.grh.controller.web.achat.PaiementAchatController`.
- Les évolutions de base sont isolées dans `db/achat/migration_facture_fournisseur_portail.sql`. L’exécuter après
  `db/achat/achat_schema.sql` sur une nouvelle base, ou après sauvegarde sur une base existante.

### Note d’environnement

Le projet se compile avec le JDK 17 ou 21. Avec le JDK 25 installé par défaut sur ce poste, Lombok 1.18.34 (imposé par
Spring Boot 3.3.5) ne génère plus les accesseurs et la compilation échoue sur des classes antérieures à ces modules.
Lancer Maven avec `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64`, ou monter la version de Lombok.
