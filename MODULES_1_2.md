# Modules 1 à 4 du processus achat — alignement sur `Guide.md`

Ce document récapitule la mise en conformité des modules 1 (demande d'achat), 2 (consultation),
3 (validation) et 4 (bon de commande) avec le circuit décrit dans `Guide.md`, lu avec
`PROCESSUS_ACHAT_complet.docx`.

Les modules 1 à 4 existaient déjà. Ce qui change ici, c'est **qui fait quoi** : le circuit de
`Guide.md` distingue le *responsable* d'un département, qui émet la demande, et son *directeur*,
qui la valide — là où le code faisait valider par le responsable lui-même.

## Le circuit de Guide.md

```
responsable de département  ──émet──▶  DA (brouillon)
directeur du département    ──valide──▶ DA validée  ──soumission──▶
directeur du service achat  ──consulte le stock──▶  stock suffisant ? ──oui──▶ dispatch vers le département
                                                                      └──non──▶ consultation (≥ 3 fournisseurs)
finance                     ──confirme le budget──▶
direction générale          ──choix final du fournisseur──▶
acheteur                    ──bon de commande (engagement)──▶ approbation ──▶ envoi au fournisseur
```

## Module 1 — Demande d'achat

### Ce qui change

- Le valideur est désormais le **directeur du département demandeur** (`departement.id_directeur`),
  et non plus son responsable (`departement.id_responsable`). Le responsable est l'émetteur.
- La validation vaut pour **toutes les demandes, MP comme HMP**. L'ancienne règle, héritée de la
  tâche 1.3 du document, ne l'exigeait que pour les HMP ; `Guide.md` ne fait pas cette distinction.
- Aucune DA ne peut être soumise au service achat sans la validation de son directeur. La règle est
  tenue à la fois par le service (`DemandeAchatService.soumettre`) et par la base
  (`CHECK da_directeur_requis` : hors brouillon, `id_directeur` est obligatoire).
- Un brouillon se verrouille dès que le directeur l'a validé : le demandeur ne peut plus le modifier
  sans repasser par lui.
- Contrôles serveur : le créateur ne valide jamais sa propre DA, le valideur doit être le directeur
  du département de la DA, la double validation est refusée, et un département sans directeur donne
  un message explicite au lieu d'un refus opaque.
- La colonne `demande_achat.id_valideur_hierarchique` est conservée mais n'est plus alimentée : elle
  est marquée comme héritée par un `COMMENT`. C'est `id_directeur` qui fait foi.

### Pages

- `/achat/demandes` : mes demandes, et le bloc « DA à valider — directeur de département » pour les
  départements que l'utilisateur dirige.
- `/achat/demandes/{id}` : détail, bouton « Valider la demande » pour le directeur, bouton
  « Soumettre » pour le demandeur une fois la validation obtenue.
- `POST /achat/demandes/{id}/validation-directeur` remplace `/validation-hierarchique`.

## Module 2 — Consultation du stock et des fournisseurs

### Ce qui change

- Le contrôle du stock et le dispatch passent du **magasinier** au **directeur du service achat**,
  conformément à `Guide.md` : il reçoit toutes les demandes soumises, consulte le stock de chacune,
  puis dispatche ou ouvre la consultation. Le magasinier garde les réceptions (modules 5 et 6).
- Le département qui porte la fonction achat est désigné par `departement.est_service_achat`
  (un seul, garanti par un index unique), et non par comparaison sur son nom.
- Le dispatch trace sa **destination** : `mouvement_stock.id_dept_destination` porte le département
  demandeur. Le stock disponible reste calculé globalement : les modules 5, 6 et 7 ne changent pas.
- L'écran de vérification indique, ligne par ligne, « Oui — dispatch » ou « Non — à consulter »,
  ce qui matérialise le « le système sort s'il a du stock ou non » de `Guide.md`.

La comparaison des offres (au moins 3 fournisseurs, écarts de prix et de délais face aux seuils,
priorités délai / marge) était déjà conforme et n'a pas été touchée.

### Pages

- `/achat/stock` : toutes les DA soumises, quel que soit le département.
- `/achat/stock/{id}` : stock par ligne, verdict par ligne, bouton « Vérifier et dispatcher vers … ».

## Le fournisseur devient un rôle connecté

Le fournisseur n'était qu'une fiche. Il a maintenant un compte et un espace.

- Rôle `Fournisseur` dans la table `role`, compte dans `responsable` comme tous les autres acteurs,
  rattaché à sa fiche par `fournisseur.id_responsable` (unique).
- Un pro-forma a désormais **une origine exclusive** : saisi par l'acheteur (`id_acheteur`) comme
  avant, ou déposé par le fournisseur lui-même (`id_fournisseur_saisie`). Le
  `CHECK proforma_origine` interdit les deux à la fois comme aucun des deux.
- **Cloisonnement** : depuis son espace, le fournisseur voit les articles à fournir et sa seule
  offre. Aucune méthode de comparaison n'est exposée à son contrôleur : il ne peut pas voir les
  offres de ses concurrents.
- Une seule offre par consultation : une fois déposée, elle s'affiche en lecture seule.
- Module 4 : le fournisseur consulte les bons de commande qui lui sont adressés, et seulement
  **après leur envoi** — un BC en préparation ou en cours d'approbation n'engage pas l'entreprise.

### Pages

- `/achat/fournisseur/consultations` : consultations ouvertes, état de mon offre.
- `/achat/fournisseur/consultations/{daId}` : dépôt du pro-forma, puis consultation de mon offre.
- `/achat/fournisseur/commandes` et `/achat/fournisseur/commandes/{id}` : mes BC reçus.

## Modules 3 et 4

Aucun changement de code.

- Module 3 : « le directeur général fait le choix final » était déjà en place —
  `ValidationAchatService.choisirOffre()` est réservé au DG, exige la confirmation budgétaire de la
  finance et refuse le créateur de la demande.
- Module 4 : le « → directeur achat » de `Guide.md` est couvert par le mécanisme d'approbation
  existant. Pour que ce soit le directeur achat qui approuve l'engagement, il suffit de pointer la
  table `niveau_approbation` sur le rôle voulu — c'est une donnée de configuration.
  Valeurs livrées : N1 = Manager, N2 = Directeur, N3 = Direction générale.

## Tables et colonnes ajoutées

| Table | Colonne | Rôle |
| --- | --- | --- |
| `departement` | `id_directeur` | le directeur qui valide les DA du département |
| `departement` | `est_service_achat` | désigne le département porteur de la fonction achat |
| `demande_achat` | `id_directeur`, `date_validation_directeur` | validation du directeur (toutes DA) |
| `mouvement_stock` | `id_dept_destination` | département destinataire du dispatch |
| `fournisseur` | `id_responsable` | compte de connexion du fournisseur |
| `proforma` | `id_fournisseur_saisie` | offre déposée par le fournisseur ; `id_acheteur` devient nullable |

Contraintes ajoutées : `dept_directeur_distinct`, `ux_departement_service_achat`,
`da_directeur_requis`, `da_directeur_distinct`, `da_directeur_date`, `mouvement_dest_dispatch`,
`ux_fournisseur_responsable`, `proforma_origine`. L'ancien `CHECK` qui n'exigeait la validation
hiérarchique que pour les HMP est supprimé par le script de migration.

## Installation

Le script est idempotent : le rejouer ne crée pas de doublon.

```bash
psql -U postgres -f db/taloha/grh_schema.sql
psql -U postgres -d grh -f db/taloha/grh_donnees_test.sql     # avant : fournit statut_employe ACTIF
psql -U postgres -d grh -f db/achat/achat_schema.sql
psql -U postgres -d grh -f db/achat/migration_directeur_da.sql
```

Sur une base achat déjà peuplée, `da_directeur_requis` et les deux autres `CHECK` sont posés en
`NOT VALID` : les DA historiques incomplètes sont tolérées, mais toute écriture est contrôlée. Sur
une base reconstruite depuis les scripts, on peut les valider :

```sql
ALTER TABLE demande_achat   VALIDATE CONSTRAINT da_directeur_requis;
ALTER TABLE mouvement_stock VALIDATE CONSTRAINT mouvement_dest_dispatch;
ALTER TABLE proforma        VALIDATE CONSTRAINT proforma_origine;
```

## Comptes créés (mot de passe : `motdepasse123`)

| Email | Rôle | Sert à |
| --- | --- | --- |
| `resp.informatique@entreprise.mg` | Demandeur | émettre une DA du département Informatique |
| `directeur.informatique@entreprise.mg` | Directeur | la valider |
| `resp.finance@entreprise.mg` | Demandeur | émettre une DA du département Finance |
| `directeur.finance@entreprise.mg` | Directeur | la valider |
| `resp.achat@entreprise.mg` | Demandeur | émettre une DA du département Achat |
| `directeur.achat@entreprise.mg` | Directeur | **contrôler le stock et dispatcher** (module 2) |
| `contact@f1.mg`, `contact@f2.mg`, `contact@f3.mg` | Fournisseur | déposer un pro-forma, voir ses BC |

Les acteurs des modules 3 et 4 (acheteur, finance, DG, magasinier, comptable) restent ceux de
`db/achat/achat_donnees_test.sql`.

## Principaux fichiers

- `db/achat/migration_directeur_da.sql` : schéma, contraintes et données.
- `src/main/java/mg/grh/service/achat/DemandeAchatService.java` : règles du module 1.
- `src/main/java/mg/grh/service/achat/ConsultationFournisseurService.java` : stock, dispatch et
  dépôt d'offre par le fournisseur.
- `src/main/java/mg/grh/controller/web/achat/AchatFournisseurWebController.java` et
  `src/main/resources/templates/achat/fournisseur/` : l'espace fournisseur.
- `src/main/java/mg/grh/config/ModeleGlobal.java` : attribut `estDirecteurAchat` pour le menu.

## Tests

- `ValidationDirecteurDaTest` (11 tests) : qui valide, qui ne valide pas, MP comme HMP, double
  validation, département sans directeur, blocage de la soumission, filtrage de la liste à valider.
- `DispatchStockDirecteurAchatTest` (6 tests) : le magasinier ne dispatche plus, le dispatch
  enregistre le département destinataire et la bonne quantité, cas sans stock, cas soldé,
  second contrôle refusé.
