# Test du processus d'achat de bout en bout

Ce guide déroule tout le processus décrit dans `processus_achat_final.md` (étapes 1 à 14), de la demande d'achat jusqu'à la facture soldée, avec les valeurs à saisir et les résultats attendus.

Ce scénario a été rejoué entièrement sur une base neuve. Les montants, scores et statuts indiqués sont ceux que l'application produit.

---

## 0. Préparation

### 0.1 Base de données : ordre d'exécution des scripts SQL

Tous les scripts utiles sont dans `db/taloha` (base GRH : rôles, responsables, départements, recrutement, contrats) et dans `db/achat` (module achat). Ils sont à exécuter **depuis la racine du projet**, **dans l'ordre ci-dessous**.

Cet ordre a été vérifié : sur une base vide, il reconstruit exactement la même structure que la base `grh` actuelle, et tout le scénario de ce guide fonctionne ensuite.

#### Cas 1 – Base `grh` déjà en place : seulement repartir à zéro pour le test achat

C'est le cas habituel. Les trois scripts achat suffisent, car ils ne touchent pas aux données GRH (candidats, contrats…) :

```bash
psql -U postgres -d grh -f db/achat/00_reset_achat.sql                 # 15. supprime les tables achat (anciennes et nouvelles)
psql -U postgres -d grh -f db/achat/schema_achat_final_postgresql.sql  # 16. schéma achat fourni (non modifié) : 3 erreurs attendues
psql -U postgres -d grh -f db/achat/donnees_achat_final.sql            # 17. comptes achat, départements, articles, stock, budgets, libellés
```

#### Cas 2 – Créer toute la base depuis zéro (nouvelle machine, base cassée…)

```bash
# 0. (seulement si la base existe déjà) fermer les connexions puis supprimer la base
psql -U postgres -c "SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE datname = 'grh' AND pid <> pg_backend_pid();"
psql -U postgres -c "DROP DATABASE IF EXISTS grh;"

# ---- Base GRH (db/taloha) ----
psql -U postgres          -f db/taloha/grh_schema.sql              #  1. crée la base grh et les tables GRH
psql -U postgres -d grh   -f db/taloha/migration_sexe.sql          #  2. table sexe + travailleur.sexe_id
psql -U postgres -d grh   -f db/taloha/migration_travailleur.sql   #  3. travailleur.id_candidat
psql -U postgres -d grh   -f db/taloha/migration_langue_nullable.sql  #  4. contrat_ce.langue_id facultatif
psql -U postgres -d grh   -f db/taloha/grh_donnees_test.sql        #  5. rôles, comptes, directions, départements, postes
psql -U postgres -d grh   -f db/taloha/grh_donnees_complement.sql  #  6. compte DG, employeur, candidat de test
psql -U postgres -d grh   -f db/taloha/base_miantra.sql            #  7. besoins, offres, candidatures, propositions d'embauche
psql -U postgres -d grh   -f db/taloha/grh_integration.sql         #  8. consignes d'intégration
psql -U postgres -d grh   -f db/taloha/grh_embauche.sql            #  9. lien contrat -> besoin (embauche)
psql -U postgres -d grh   -f db/taloha/migration_validation_test.sql  # 10. réponses et décisions sur les tests techniques
psql -U postgres -d grh   -f db/taloha/donnee_test_acceptation.sql # 11. données de test de la proposition d'embauche
psql -U postgres -d grh   -f db/taloha/donnee_test_embauche.sql    # 12. besoin de REMPLACEMENT de test
psql -U postgres -d grh   -f db/taloha/grh_offres_exemple.sql      # 13. offres de démonstration
psql -U postgres -d grh   -f db/taloha/grh_mots_de_passe_dev.sql   # 14. mot de passe motdepasse123 pour tous les comptes

# ---- Module achat (db/achat) ----
psql -U postgres -d grh   -f db/achat/00_reset_achat.sql                 # 15.
psql -U postgres -d grh   -f db/achat/schema_achat_final_postgresql.sql  # 16. 3 erreurs attendues
psql -U postgres -d grh   -f db/achat/donnees_achat_final.sql            # 17.
```

Les scripts 1 à 14 et 17 s'exécutent sans erreur. `donnees_achat_final.sql` complète la base GRH : il crée les comptes achat manquants (magasinier, fournisseurs, directeurs, managers), la colonne `departement.id_directeur` si elle n'existe pas, le département Achat, puis les directeurs des départements. Il peut être relancé sans créer de doublon.

Le schéma `schema_achat_final_postgresql.sql` produit **3 erreurs attendues** (le fichier n'a pas été modifié) :

| Ligne | Erreur | Effet / contournement dans l'application |
|---|---|---|
| 427 | `column "decision" does not exist` (index `uq_validation_da_finale`) | L'index n'est pas créé : l'unicité de la décision finale d'une DA est contrôlée en Java. |
| 446 | `column "statut_stock" does not exist` (index sur `mouvement_stock`) | Index non créé, sans effet fonctionnel. |
| 608 | `column "id_decision" specified more than once` (table `decision_achat`) | Table non créée : la décision de la DG est tracée dans `historique_achat` et dans le statut des fournisseurs consultés (`SELECTIONNE` / `NON_RETENU`). |

Pour recommencer le test achat depuis le début, relancer les scripts 15, 16 et 17 (cas 1).

### 0.2 Lancer l'application

```bash
mvn spring-boot:run
```

Ouvrir http://localhost:8080/login. Les fichiers déposés (devis, BL, pièces, factures, justificatifs) sont enregistrés dans `uploads/achat/`.

### 0.3 Comptes utilisés

Sur la page de connexion, saisir l'**adresse e-mail complète** de la colonne « Compte » dans le champ *Adresse e-mail*. Le mot de passe est **`motdepasse123`** pour tous les comptes. Chaque étape ci-dessous indique l'e-mail à utiliser (ligne **Connexion (e-mail)**).

| Compte | Rôle | Rôle dans le test |
|---|---|---|
| `manager.marketing@entreprise.mg` | Manager (Marketing) | Crée la DA, signale les défauts |
| `directeur.marketing@entreprise.mg` | Directeur (Marketing) | Valide la DA |
| `directeur.achat@entreprise.mg` | Directeur (département Achat) | Stock, consultation, analyse, BC, surplus, réclamations, retours |
| `dg@entreprise.mg` | Direction générale | Choisit le fournisseur |
| `magasinier@entreprise.mg` | Magasinier | Réceptions, distributions, remises des retours |
| `finance@entreprise.mg` | Financier | Factures, avoirs, paiements |
| `fournisseur1@entreprise.mg` | Fournisseur A | Devis via le portail, confirmation du BC, réponses aux réclamations |
| `fournisseur2@entreprise.mg` | Fournisseur B | Devis via le portail |
| `fournisseur3@entreprise.mg` | Fournisseur C | Devis envoyé « par e-mail », saisi par le Directeur Achat |
| `fournisseur4@entreprise.mg` | Fournisseur D | Non invité (contrôle d'accès) |
| `manager.production@entreprise.mg`, `directeur.production@entreprise.mg` | Autre département | Contrôles d'accès |

Astuce : ouvrir une fenêtre de navigation privée ou un autre navigateur par compte, pour éviter de se déconnecter et se reconnecter à chaque étape.

### 0.4 Données de départ

- **Articles** : Chaise de bureau, Souris optique USB, Clavier AZERTY USB, Écran 24 pouces, Ramette papier A4, Cartouche toner laser, Bureau 140 cm.
- **Stock initial** : 6 chaises, 3 claviers, 40 ramettes, 2 toners. Aucune souris.
- **Centres de coût / budget annuel** : CC-ACH 20 000 000, CC-MKT « Fonctionnement Marketing » 30 000 000, CC-PRD 50 000 000, CC-FIN 15 000 000 Ar.
- **Comparaison** : poids Prix 50 %, Délai de livraison 30 %, Délai de paiement 20 %. Seuils Prix 10 %, Livraison 5 jours, Paiement 30 jours. Ces valeurs se modifient dans *Achats → Seuils et pondérations* (Directeur Achat ou DG).

### 0.5 Fichiers à préparer

- un vrai **PDF** (réutilisable pour le devis, le BL, la facture, l'avoir et le justificatif de paiement) ;
- une **photo** PNG ou JPEG (pièce jointe de réclamation) ;
- un **faux PDF**, par exemple un fichier texte renommé `faux.pdf`, pour vérifier le refus.

### 0.6 À savoir

- Les dates de livraison, de constatation, de facture, d'avoir et de paiement **ne peuvent pas être dans le futur**. Utiliser la date du jour.
- La numérotation est `PREFIXE-ANNÉE-00001`. Une tentative refusée peut consommer un numéro : par exemple, le premier BR valide peut s'appeler `BR-2026-00002`. C'est normal.
- Chaque acteur reçoit des **notifications** (cloche dans la barre du haut et *Achats → Notifications*). Le fournisseur reçoit les siennes dans son espace.

---

## Étape 1 – Demande d'achat (Manager)

**Connexion (e-mail) :** `manager.marketing@entreprise.mg` · **Menu :** Achats → Demandes d'achat → *Nouvelle demande*

| Champ | Valeur |
|---|---|
| Département | Marketing |
| Centre de coût | CC-MKT – Fonctionnement Marketing |
| Priorité | Normale |
| Date souhaitée | fin du mois |
| Justification | Équipement des nouveaux postes du service Marketing |
| Ligne 1 | Chaise de bureau, **15**, spécification « Chaise de bureau ergonomique » |
| Ligne 2 (*Ajouter un article*) | Souris optique USB, **10** |

Cliquer sur **Soumettre au directeur**.

**Attendu :** « DA DA-2026-00001 soumise au directeur du département. », statut **Soumise**. La page affiche le budget du centre de coût.

**Contrôles d'accès :**
- `manager.production@entreprise.mg` ouvre `/achat/demandes/1` : « Vous n'avez pas accès à cette demande d'achat. »
- Un fournisseur (ex. `fournisseur1@entreprise.mg`) n'a pas accès aux DA.

## Étape 2 – Validation par le directeur du département

**Connexion (e-mail) :** `directeur.marketing@entreprise.mg` · **Menu :** Achats → *DA à valider* → DA-2026-00001

1. **Rejeter** sans commentaire : refusé, « Le motif / commentaire est obligatoire pour un rejet ou une demande de correction. »
2. Commentaire « Besoin justifié », puis **Approuver**.

**Attendu :** « DA approuvée : elle est transmise au Directeur Achat. », statut **Approuvée**. Le manager est notifié.

**Contrôle :** `directeur.production@entreprise.mg` ne voit pas la DA et ne peut pas la valider (« Vous n'êtes pas le directeur du département demandeur. »).

## Étape 3 – Contrôle du stock et distribution du stock existant

**Connexion (e-mail) :** `directeur.achat@entreprise.mg` · **Menu :** Achats → *Contrôle du stock* → **Contrôler le stock** (DA-2026-00001)

| Article | Demandée | Disponible / libre | Servie par le stock | Reste à acheter |
|---|---|---|---|---|
| Chaise de bureau | 15 | 6 | **6** | 9 |
| Souris optique USB | 10 | 0 | **0** | 10 |

Saisir 7 chaises est refusé (stock libre insuffisant). Saisir 6 et 0, puis **Valider le contrôle**.

**Attendu :** « Stock contrôlé : la quantité manquante peut être mise en consultation. », DA **En traitement achat**. Le magasinier est notifié.

**Connexion (e-mail) :** `magasinier@entreprise.mg` · **Menu :** Achats → *Distributions*, ligne Chaise (à servir 6) :
- 7 : refusé, « Quantité distribuable maximale : 6 ».
- 6, puis **Remettre** : « Sortie de stock enregistrée : articles remis au département. » Le stock de chaises tombe à 0.

**Contrôle :** `directeur.achat@entreprise.mg` ne peut pas distribuer (« Action réservée au Magasinier. »).

## Étape 4 – Consultation des fournisseurs et devis

**Connexion (e-mail) :** `directeur.achat@entreprise.mg` · DA-2026-00001 → **Consulter les fournisseurs** (quantités : 9 chaises, 10 souris)

Cocher **fournisseur1, fournisseur2, fournisseur3** et **décocher fournisseur4** (tous sont cochés par défaut). Commentaire « Merci de chiffrer », puis **Envoyer la demande de devis**.

**Attendu :** « Consultation CONS-2026-00001 créée, 3 fournisseur(s) invité(s). » Les trois fournisseurs sont notifiés.

### Les trois devis

| | Devis A | Devis B | Devis C |
|---|---|---|---|
| Saisi par | `fournisseur1@entreprise.mg` (portail) | `fournisseur2@entreprise.mg` (portail) | `directeur.achat@entreprise.mg` (reçu par e-mail) |
| N° | DEV-A-2026-01 | DEV-B-77 | DEV-C-12 |
| Valable jusqu'au | 31/01/2027 | 31/01/2027 | 31/01/2027 |
| PU chaise HT / TVA | 800 000 / 20 % | 760 000 / 20 % | 840 000 / 20 % |
| PU souris HT / TVA | 80 000 / 20 % | 76 000 / 20 % | 84 000 / 20 % |
| Frais de livraison | 400 000 | 380 000 | 420 000 |
| Délai de livraison | 5 j | 10 j | 3 j |
| Délai de paiement | 30 j | 0 j | 60 j |
| **Total comparé** (HT + TVA + frais) | **10 000 000** | **9 500 000** | **10 500 000** |

- **Devis A** : `fournisseur1@entreprise.mg` → *Demandes de devis* → Ouvrir. Déposer d'abord le **faux PDF** : « Devis original : un fichier PDF valide est attendu. » Puis le vrai PDF : « Votre devis a été transmis au service achat. »
- **Devis B** : `fournisseur2@entreprise.mg`, même écran. Il ne voit que sa propre invitation : l'URL de celle de fournisseur1 répond « Cette consultation ne vous est pas adressée. »
- **Devis C** : `directeur.achat@entreprise.mg` → consultation CONS-2026-00001 → ligne fournisseur3 → **Saisir le devis reçu**, avec le PDF. Message : « Devis enregistré. »
- **Contrôle :** `fournisseur4@entreprise.mg` n'a aucune demande de devis. Aucun fournisseur ne voit les prix des concurrents.

## Étape 5 – Analyse comparative (Directeur Achat)

**Connexion (e-mail) :** `directeur.achat@entreprise.mg` · CONS-2026-00001 → bloc *Analyse comparative et transmission à la DG* → commentaire « Trois offres reçues » → **Analyser et transmettre**

**Attendu :** « Analyse comparative calculée et transmise à la Direction générale. », puis le tableau comparatif :

| Critère (poids, seuil, référence) | C – fournisseur3 | A – fournisseur1 | B – fournisseur2 |
|---|---|---|---|
| Prix (50 %, 10 %, réf. 9 500 000) | +1 000 000 (10,53 %) **seuil dépassé** → 90,48 → 45,24 | +500 000 (5,26 %) → 95 → 47,5 | 0 → 100 → 50 |
| Livraison (30 %, 5 j, réf. 3 j) | 0 j → 100 → 30 | +2 j → 60 → 18 | +7 j **seuil dépassé** → 30 → 9 |
| Paiement (20 %, 30 j, réf. 60 j) | 0 j → 100 → 20 | 30 j → 50 → 10 | 60 j **seuil dépassé** → 0 → 0 |
| **Score final** | **95,24** (1 seuil dépassé) – *Recommandé* | **75,5** (dans les seuils) | **59** (2 seuils dépassés) |

**Contrôles :**
- `dg@entreprise.mg` ne peut pas lancer l'analyse (« Action réservée au Directeur Achat. »).
- `magasinier@entreprise.mg` et `manager.marketing@entreprise.mg` n'ont pas accès aux consultations ni au comparatif : « Les consultations et les prix des fournisseurs sont réservés au Directeur Achat, à la DG et à la Finance. »

## Étape 6 – Décision de la Direction générale

**Connexion (e-mail) :** `dg@entreprise.mg` · Achats → Consultations → CONS-2026-00001 → **Tableau comparatif** → bloc *Décision de la Direction générale*

1. Sélectionner **fournisseur1** (devis A) **sans motif**, puis **Retenir ce fournisseur** : refusé, « Motif obligatoire : le devis retenu n'est pas celui recommandé (meilleur score). »
2. Motif « Fournisseur A : meilleur équilibre prix / délai, déjà référencé », puis **Retenir ce fournisseur**.

**Attendu :** « Fournisseur retenu : le Directeur Achat peut préparer le bon de commande. » La consultation passe à **Terminée**, fournisseur1 à **Sélectionné**, fournisseur2 et fournisseur3 à **Non retenu** (et ils sont notifiés).

Les autres décisions possibles (avec motif obligatoire) sont *Demander des précisions*, *Nouvelle consultation* et *Rejeter l'achat*.

## Étape 7 – Bon de commande

**Connexion (e-mail) :** `directeur.achat@entreprise.mg` · Achats → Bons de commande → *À créer* → **Préparer le BC**

**Attendu :** « Bon de commande BC-2026-00001 préparé à partir du devis retenu… », statut **Brouillon** :

| Article | Qté | PU HT | TVA | Montant HT |
|---|---|---|---|---|
| Chaise de bureau | 9 | 800 000 | 20 % | 7 200 000 |
| Souris optique USB | 10 | 80 000 | 20 % | 800 000 |
| **Total** | | | | **HT 8 000 000 · TVA 1 600 000 · TTC 9 600 000** |

Délais repris du devis : livraison 5 jours, paiement 30 jours. Les frais de livraison servent à la comparaison des devis, mais le BC du schéma n'a pas de colonne de frais. *Version imprimable / PDF* affiche le BC à imprimer.

Cliquer sur **Envoyer au fournisseur** : « Bon de commande envoyé au fournisseur : il doit le confirmer dans son espace. » Après l'envoi, toute modification du BC exige un **motif d'avenant** et reste tracée.

**Connexion (e-mail) :** `fournisseur1@entreprise.mg` · *Bons de commande* → BC-2026-00001 → commentaire « Livraison sous 5 jours » → **Confirmer la commande**. Message : « Commande confirmée. Livrez avec votre bon de livraison. » BC **Confirmé**.

**Contrôle :** `fournisseur2@entreprise.mg` ouvre le BC : « Ce bon de commande ne vous est pas adressé. »

## Étape 8 – Livraison et bon de réception (Magasinier)

**Connexion (e-mail) :** `magasinier@entreprise.mg` · Achats → Réceptions → BC-2026-00001 → **Nouvelle livraison (BL + BR)**

En-tête : N° BL **BL-A-001**, date du jour, livreur « Rakoto », BL scanné (PDF).

1. Chaise : reçue 7, acceptée 7. Souris : reçue **12**, acceptée **12**. Cliquer sur **Enregistrer et valider le BR** : refusé, « Souris optique USB : acceptée (12) > reste à livrer (10). Placez l'excédent en quarantaine… ». Rien n'est créé, ni BR ni BL.
2. Souris : reçue 12, acceptée **10**, quarantaine **2**, commentaire « 2 souris en trop ». Cliquer sur **Enregistrer et valider le BR**.

**Attendu :** « Bon de réception BR-2026-00002 enregistré et validé : stock mis à jour. » BC **Partiellement livré**. Le surplus de 2 souris est créé **en attente** et le Directeur Achat est notifié.

| Article | Commandée | Reçue | Acceptée | Surplus en attente | Conforme | RLA |
|---|---|---|---|---|---|---|
| Chaise | 9 | 7 | 7 | 0 | 7 | **2** |
| Souris | 10 | 12 | 10 | 2 | 10 | **0** |

Stock : chaises disponibles 7 ; souris disponibles 10 et 2 en quarantaine.

## Étape 9 – Surplus

**Connexion (e-mail) :** `directeur.achat@entreprise.mg` · Achats → **Surplus** → ligne « 2 Souris »

- `magasinier@entreprise.mg` voit la liste mais ne peut pas décider (« Action réservée au Directeur Achat. »).
- **Refuser** sans motif : « Le motif du refus est obligatoire. »
- Motif « Pas de besoin supplémentaire », puis **Refuser** : « Surplus refusé : un bon de retour a été préparé pour le magasinier. » Le bon **RET-2026-00001** est créé (motif *Surplus refusé*, statut Brouillon).

Achats → Retours → RET-2026-00001 → **Autoriser le retour** (Directeur Achat). Puis, avec `magasinier@entreprise.mg`, **Remis au fournisseur** : une preuve vide est refusée ; « Remis au livreur Rakoto, bordereau 0012 » est accepté avec « Remise au fournisseur enregistrée : sortie de stock effectuée. »

**Attendu :** RET-2026-00001 **Remis au fournisseur**, souris en quarantaine 0. Avec *Accepter*, le surplus aurait été ajouté au conforme sans jamais rendre le RLA négatif.

## Étape 10 – Distribution des articles reçus

**Connexion (e-mail) :** `magasinier@entreprise.mg` · Achats → *Distributions* : Chaise à servir **7**, puis **Remettre** ; Souris à servir **10**, puis **Remettre**.

**Attendu :** stock chaises 0, souris 0. La DA reste **En traitement achat**, car il manque encore 2 chaises.

## Étape 11 – Réclamation (défaut constaté au département)

**Connexion (e-mail) :** `manager.marketing@entreprise.mg` · Achats → Demandes d'achat → DA-2026-00001 → section *Suite du dossier* → ligne **Bon de réception BR-2026-00002** → Ouvrir → ligne Souris → **Créer une réclamation**

1. Quantité **11** : « Quantité maximale réclamable sur cette ligne : 10. »
2. Saisir :

| Champ | Valeur |
|---|---|
| Quantité | 2 |
| Type | Défaut de fonctionnement |
| Date de constatation | aujourd'hui |
| Solution demandée | Remplacement |
| Où se trouvent les articles ? | Déjà remis au département |
| Description | Clic gauche ne répond pas sur 2 souris |
| Pièces | la photo PNG et le PDF |

Cliquer sur **Enregistrer la réclamation**. Message : « Réclamation RCL-2026-00001 enregistrée : les articles concernés sont en quarantaine… »

**Attendu :** souris en quarantaine 2. La DA affiche 8 souris remises au département. Souris réclamée 2, conforme 8, **RLA 2**.

**Contrôles :**
- `manager.production@entreprise.mg` ouvre `/achat/receptions/2` : « Accès refusé à ce bon de réception. »
- `manager.marketing@entreprise.mg` ne peut pas envoyer la réclamation au fournisseur (« Action réservée au Directeur Achat. »).

**Suite :**
1. `directeur.achat@entreprise.mg` → Achats → Réclamations → RCL-2026-00001 → **Vérifiée : envoyer au fournisseur**. Message : « Réclamation envoyée au fournisseur. »
2. `fournisseur1@entreprise.mg` → *Réclamations* → RCL-2026-00001. Il voit les pièces jointes. Solution **Remplacement**, réponse « Nous remplaçons les 2 souris sous 3 jours », puis **Envoyer**. Statut : **Remplacement en attente**.
   `fournisseur2@entreprise.mg` ne peut pas ouvrir cette réclamation.
3. `directeur.achat@entreprise.mg` → **Accepter la proposition**. Message : « Proposition du fournisseur acceptée. »

## Étape 12 – Bon de retour des articles défectueux

**Connexion (e-mail) :** `directeur.achat@entreprise.mg` · RCL-2026-00001 → **Préparer le bon de retour** → quantité 2, motif *Mauvaise qualité*, commentaire « Souris défectueuses » → **Créer le bon de retour**

RET-2026-00002 → **Autoriser le retour**. Puis, avec `magasinier@entreprise.mg`, **Remis au fournisseur** avec la preuve « Remis au livreur du fournisseur ».

**Attendu :** RET-2026-00002 **Remis au fournisseur**, souris en quarantaine 0.

## Étape 13 – Facture fournisseur et rapprochement à trois pièces

**Connexion (e-mail) :** `finance@entreprise.mg` · Achats → Bons de commande → BC-2026-00001 → **Saisir une facture**

| Champ | Valeur |
|---|---|
| N° de facture du fournisseur | FA-A-0451 |
| Date de facture / échéance | aujourd'hui / +30 jours |
| PDF original | le PDF |
| Chaise | qté facturée **9**, PU 800 000, TVA 20 |
| Souris | qté facturée **10**, PU 80 000, TVA 20 |

Cliquer sur **Enregistrer et rapprocher**.

**Attendu :** la facture **FAC-2026-00001** (TTC 9 600 000) est enregistrée avec le statut **Bloquée**, car elle facture plus que la quantité reçue conforme :

| Article | Commandée | Conforme | Facturée | Écart | Contesté TTC |
|---|---|---|---|---|---|
| Chaise | 9 | 7 | 9 | 2 | 1 920 000 |
| Souris | 10 | 8 | 10 | 2 | 192 000 |
| **Total contesté** | | | | | **2 112 000** |

**Le paiement est entièrement bloqué** tant que la facture est *Bloquée*, y compris la partie non contestée. Sur la page de la facture :
- « Payable maintenant » vaut **0** ;
- le bouton **Payer** est grisé (cadenas) ;
- un encadré « Paiement bloqué » indique comment régulariser (voir l'étape 13 bis).

**Contrôle :** `directeur.achat@entreprise.mg` ne peut pas saisir de facture.

## Étape 14 – Paiement impossible tant que la facture est bloquée

**Connexion (e-mail) :** `finance@entreprise.mg` · Achats → **Paiements**

**Attendu :**
- Le tableau des factures à régler est vide (« Aucune facture avec un montant payable »).
- FAC-2026-00001 apparaît dans la section **Factures bloquées : paiement impossible** : contesté 2 112 000, motif du blocage, bouton **Payer** grisé et lien **Régulariser** vers la facture.
- Un paiement envoyé malgré tout (par exemple avec un formulaire modifié) est refusé côté serveur : « La facture FAC-2026-00001 est bloquée par le rapprochement BC / BR / facture : aucun paiement n'est possible avant sa régularisation. »

**Contrôle :** `directeur.achat@entreprise.mg` ne peut pas accéder aux paiements.

---

## Étape 8 bis – Livraisons complémentaires et remplacement

**Connexion (e-mail) :** `magasinier@entreprise.mg` · Réceptions → BC-2026-00001

1. **Nouvelle livraison**, BL **BL-A-002**, chaise reçue 3, acceptée 3 : refusé, car acceptée (3) > reste à livrer (2).
2. Chaise reçue 2, acceptée 2 : BR enregistré et validé (BR-2026-00004).
3. Bouton **Remplacement pour RCL-2026-00001 (2 Souris optique USB)**, BL **BL-A-003**, souris reçue 2, acceptée 2 : BR-2026-00005.

**Attendu :** RCL-2026-00001 **Résolue**. BC **Livré**. RLA 0 sur les deux lignes (chaise conforme 9 ; souris acceptée 12, réclamée 2, conforme 10).
Comme la facture FAC-2026-00001 du BC est bloquée, `finance@entreprise.mg` reçoit à chaque BR la notification « Livraison reçue : facture FAC-2026-00001 à recontrôler ».

`magasinier@entreprise.mg` → Distributions : chaise 2, puis souris 2.
**Attendu :** DA-2026-00001 **Clôturée automatiquement** (15 chaises et 10 souris remises) et le manager est notifié.

## Étape 11 bis – Réclamation soldée par un avoir

**Connexion (e-mail) :** `manager.marketing@entreprise.mg` · DA → BR-2026-00002 → ligne Chaise → **Créer une réclamation** : quantité 1, type *Détérioration*, solution demandée *Avoir*, « Déjà remis au département », description « Dossier fissuré », photo. La réclamation RCL-2026-00002 est créée.

1. `directeur.achat@entreprise.mg` : **Vérifiée : envoyer au fournisseur**.
2. `fournisseur1@entreprise.mg` : solution **Avoir**, réponse « Nous établissons un avoir pour 1 chaise ». Statut **Acceptée**.
3. `directeur.achat@entreprise.mg` : **Accepter la proposition**, puis **Préparer le bon de retour** (1, motif *Détérioration*) → RET-2026-00003 → **Autoriser le retour**. `magasinier@entreprise.mg` : **Remis au fournisseur**.

**Attendu :** ligne Chaise : réclamée 1, conforme 8, **annulée 1**, RLA 0. Aucun remplacement n'est attendu. La DA reste **Clôturée** : 14 chaises remises plus 1 annulée par avoir couvrent les 15 demandées.

## Étape 13 bis – Régulariser la facture pour débloquer le paiement

Une facture bloquée se débloque de quatre façons, toutes depuis sa page (Achats → Factures → FAC-2026-00001), compte `finance@entreprise.mg` :

| Situation | Action | Effet |
|---|---|---|
| Livraison ou remplacement manquant | Attendre le BR du magasinier, puis **Relancer le rapprochement** | *Conforme* si les quantités conformes couvrent la facture |
| Le fournisseur accorde un avoir pour l'écart | **Enregistrer un avoir du fournisseur** (PDF obligatoire) | Rapprochement relancé automatiquement, l'avoir est déduit du reste dû |
| Écart justifié (contrat, acompte prévu…) | **Accepter en exception** avec un motif | Statut *Acceptée en exception*, payable, motif tracé |
| Facture erronée | **Annuler la facture** (motif), puis saisir la facture corrigée | La nouvelle facture repasse au rapprochement |

Dans ce scénario, on utilise les deux premières :

1. **Relancer le rapprochement** : les livraisons de l'étape 8 bis ont couvert les souris, mais la chaise de l'étape 11 bis est annulée. La facture reste **bloquée** : « Chaise de bureau : 9 facturé(s) pour 8 reçu(s) conforme(s)… Montant contesté : 960000.00 Ar » (1 chaise × 800 000 × 1,2). Le paiement est toujours refusé.
2. **Enregistrer un avoir du fournisseur** sans PDF : « Joignez le PDF original : Avoir original du fournisseur. »
3. N° **AV-A-001**, date du jour, réclamation liée **RCL-2026-00002**, montant HT **800 000**, TVA 20, motif « Chaise détériorée », PDF, puis **Enregistrer l'avoir**. Message : « Avoir enregistré : il est déduit du montant dû. »

**Attendu :** la facture passe automatiquement à **Conforme** et RCL-2026-00002 à **Résolue**. Avoirs 960 000, reste dû et payable maintenant 9 600 000 − 960 000 = **8 640 000**. Le bouton **Payer** est actif et la facture n'est plus dans la section des factures bloquées.

## Étape 14 bis – Paiement partiel puis solde

**Connexion (e-mail) :** `finance@entreprise.mg` · Achats → **Paiements**. FAC-2026-00001 : TTC 9 600 000, avoirs 960 000, payable 8 640 000, *À payer*.

1. Montant **9 000 000** : refusé, « Le montant affecté à FAC-2026-00001 dépasse le montant payable (8640000.00 Ar). »
2. Montant 5 000 000 **sans justificatif** : refusé.
3. Date du jour, mode **Virement**, référence **VIR-0001**, justificatif PDF, **5 000 000** : « Paiement PAI-2026-00001 enregistré et affecté aux factures sélectionnées. » La facture est **Partiellement payée**, reste dû 3 640 000. `fournisseur1@entreprise.mg` voit « Partiellement payée » dans *Factures et paiements*.
4. Mode **Chèque**, référence **CHQ-778812**, justificatif, **3 640 000** : PAI-2026-00002.

**Attendu final :** FAC-2026-00001 **Soldée** (payé 8 640 000, reste dû 0). Plus aucune facture n'est à payer. `fournisseur1@entreprise.mg` voit **Soldée**.

---

## Étape 15 (facultative) – Remplacement après clôture de la DA

Ce cas montre la réouverture automatique de la DA.

1. `manager.marketing@entreprise.mg` : BR-2026-00002 → Souris → réclamation : 1, *Défaut de fonctionnement*, *Remplacement*, « Déjà remis au département », description « Molette cassée ». La réclamation RCL-2026-00003 est créée.
2. `directeur.achat@entreprise.mg` : envoyer. `fournisseur1@entreprise.mg` : solution **Remplacement**.
   **Attendu :** DA-2026-00001 repasse **En traitement achat** (historique : *REOUVERTURE*) et le BC repasse **Partiellement livré**.
3. `directeur.achat@entreprise.mg` : accepter la proposition, puis préparer le bon de retour (1, *Mauvaise qualité*) et l'autoriser. `magasinier@entreprise.mg` : remis au fournisseur.
4. `magasinier@entreprise.mg` : **Remplacement pour RCL-2026-00003**, BL-A-004, souris reçue 1, acceptée 1. Puis Distributions : souris 1.
   **Attendu :** RCL-2026-00003 **Résolue**, BC **Livré**, DA **Clôturée** à nouveau.

---

## Récapitulatif de l'état final (après l'étape 14 bis)

| Document | Statut attendu |
|---|---|
| DA-2026-00001 | Clôturée |
| CONS-2026-00001 | Terminée (fournisseur1 Sélectionné ; fournisseur2 et fournisseur3 Non retenus) |
| BC-2026-00001 | Livré (TTC 9 600 000) |
| BR-2026-00002 / 00004 / 00005 | Validés |
| Surplus 2 souris | Refusé, retourné par RET-2026-00001 |
| RCL-2026-00001 (2 souris, remplacement) | Résolue |
| RCL-2026-00002 (1 chaise, avoir) | Résolue |
| RET-2026-00001 / 00002 / 00003 | Remis au fournisseur |
| FAC-2026-00001 | Conforme, Soldée |
| AV-A-001 | 960 000 TTC, lié à RCL-2026-00002 |
| PAI-2026-00001 / 00002 | 5 000 000 (virement) + 3 640 000 (chèque) |
| Stock chaise / souris | 0 / 0 (dispo et quarantaine) |

## Récapitulatif des contrôles d'accès

| Qui | Tente | Résultat |
|---|---|---|
| Manager d'un autre département | Voir ou annuler la DA, voir le BR | Refusé |
| Directeur d'un autre département | Valider la DA | Refusé |
| Directeur Achat | Distribuer, remettre un retour, saisir une facture, payer | Refusé (réservé au Magasinier ou à la Finance) |
| DG | Lancer l'analyse comparative | Refusé (réservé au Directeur Achat) |
| Magasinier, Manager | Consultations, devis, comparatif | Refusé (Directeur Achat, DG, Finance uniquement) |
| Magasinier | Décider d'un surplus | Refusé (Directeur Achat) |
| Fournisseur non invité / concurrent | Voir une consultation, un BC, une réclamation, un devis d'un autre | Refusé |
| Fournisseur | Pages internes (`/achat/factures`, comparatif…) | Refusé |
