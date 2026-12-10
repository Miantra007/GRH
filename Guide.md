- departement : ayant des responsable 
    - info 
    - finance
    - achat
- departement ayant directeur

- responsable departement -> envoie des demandes vers directeur departement
- directeur departement recoit demande et valide

- directeur departement achat -> recoit tous les demandes de chaque departement -> consulte stock pour chaque demande 
- le systeme sort si il a de stock ou non
- Si oui -> bouton dispatch stock vers le stock du departement 
- Si non -> bouton consulter fournisseur (au moins 3)-> sort le proforma de tous les fournisseur par rapport seuil (kpi) 
- Le directeur generale fait le choix final
- Bon commande -> rattacher au fournisseur choisit -> remplit formulaire de bon de commande (engagement) -> directeur achat

Dans le table de DA on doit ajouter id_directeur qui le valide

┌──────────────────────────────────────┬─────────────┬─────────────────────────────────────────────┬──────────────────────────────────┐
│                Email                 │    Rôle     │                   Sert à                    │            Arrive sur            │
├──────────────────────────────────────┼─────────────┼─────────────────────────────────────────────┼──────────────────────────────────┤
│ resp.informatique@entreprise.mg      │ Demandeur   │ émettre une DA (module 1)                   │ /achat/demandes                  │
├──────────────────────────────────────┼─────────────┼─────────────────────────────────────────────┼──────────────────────────────────┤
│ directeur.informatique@entreprise.mg │ Directeur   │ valider cette DA                            │ /achat/demandes                  │
├──────────────────────────────────────┼─────────────┼─────────────────────────────────────────────┼──────────────────────────────────┤
│ resp.finance@entreprise.mg           │ Demandeur   │ émettre une DA du dépt Finance              │ /achat/demandes                  │
├──────────────────────────────────────┼─────────────┼─────────────────────────────────────────────┼──────────────────────────────────┤
│ directeur.finance@entreprise.mg      │ Directeur   │ valider cette DA                            │ /achat/demandes                  │
├──────────────────────────────────────┼─────────────┼─────────────────────────────────────────────┼──────────────────────────────────┤
│ resp.achat@entreprise.mg             │ Demandeur   │ émettre une DA du dépt Achat                │ /achat/demandes                  │
├──────────────────────────────────────┼─────────────┼─────────────────────────────────────────────┼──────────────────────────────────┤
│ directeur.achat@entreprise.mg        │ Directeur   │ contrôler le stock et dispatcher (module 2) │ /achat/stock                     │
├──────────────────────────────────────┼─────────────┼─────────────────────────────────────────────┼──────────────────────────────────┤
│ contact@f1.mg                        │ Fournisseur │ déposer son pro-forma, voir ses BC          │ /achat/fournisseur/consultations │
├──────────────────────────────────────┼─────────────┼─────────────────────────────────────────────┼──────────────────────────────────┤
│ contact@f2.mg                        │ Fournisseur │ idem                                        │ /achat/fournisseur/consultations │
├──────────────────────────────────────┼─────────────┼─────────────────────────────────────────────┼──────────────────────────────────┤
│ contact@f3.mg                        │ Fournisseur │ idem — il en faut 3 minimum                 │ /achat/fournisseur/consultations │
└──────────────────────────────────────┴─────────────┴─────────────────────────────────────────────┴──────────────────────────────────┘





┌──────────────────────────┬────────────────────┬────────────────────────────────────────┬────────────────────────────────────┐
│          Email           │        Rôle        │                 Sert à                 │              Vient de              │
├──────────────────────────┼────────────────────┼────────────────────────────────────────┼────────────────────────────────────┤
│ finance@entreprise.mg    │ Financier          │ confirmer le budget (tâche 3.1)        │ grh_donnees_complement.sql         │
├──────────────────────────┼────────────────────┼────────────────────────────────────────┼────────────────────────────────────┤
│ dg@entreprise.mg         │ Direction générale │ choix final du fournisseur (tâche 3.3) │ grh_donnees_complement.sql         │
├──────────────────────────┼────────────────────┼────────────────────────────────────────┼────────────────────────────────────┤
│ acheteur@entreprise.mg   │ Acheteur           │ créer le bon de commande (module 4)    │ achat_donnees_test.sql — non mergé │
├──────────────────────────┼────────────────────┼────────────────────────────────────────┼────────────────────────────────────┤
│ magasinier@entreprise.mg │ Magasinier         │ réceptions (modules 5 et 6)            │ achat_donnees_test.sql — non mergé │
└──────────────────────────┴────────────────────┴────────────────────────────────────────┴────────────────────────────────────┘


### test

--- 



Module 1 — Émission + validation directeur

┌─────┬─────────────────────────┬────────────────────────┬────────────────────────────────────────────┬────────────────────────────────┐
│  #  │         Compte          │           Où           │                   Action                   │        Résultat attendu        │
├─────┼─────────────────────────┼────────────────────────┼────────────────────────────────────────────┼────────────────────────────────┤
│     │                         │ /achat/demandes →      │ Département Informatique, CC-INFO, type    │ DA créée en brouillon, mention │
│ 1   │ resp.informatique@      │ Nouvelle DA            │ HMP, 2 lignes (SOURIS-USB qté 10,          │  « en attente du directeur »   │
│     │                         │                        │ CLAVIER-USB qté 5), justification + date   │                                │
├─────┼─────────────────────────┼────────────────────────┼────────────────────────────────────────────┼────────────────────────────────┤
│     │                         │                        │ Section « DA à valider » → Examiner →      │ La DA apparaît (c'est la       │
│ 2   │ directeur.informatique@ │ /achat/demandes        │ Valider                                    │ correction du tour précédent), │
│     │                         │                        │                                            │  validation enregistrée        │
├─────┼─────────────────────────┼────────────────────────┼────────────────────────────────────────────┼────────────────────────────────┤
│ 3   │ resp.informatique@      │ /achat/demandes/{id}   │ Le bouton Soumettre est maintenant actif → │ DA passe au statut SOUMIS,     │
│     │                         │                        │  cliquer                                   │ part au service achat          │
└─────┴─────────────────────────┴────────────────────────┴────────────────────────────────────────────┴────────────────────────────────┘

Point de contrôle important : à l'étape 1, le menu « Département » ne doit proposer que Informatique / Finance / Achat. Et directeur.informatique@ ne doit pas avoir de bouton « Nouvelle DA ».

Module 2 — Stock + dispatch (directeur du service achat)

┌─────┬──────────────────┬──────────────┬────────────────────────────────┬─────────────────────────────────────────────────────────────┐
│  #  │      Compte      │      Où      │             Action             │                      Résultat attendu                       │
├─────┼──────────────────┼──────────────┼────────────────────────────────┼─────────────────────────────────────────────────────────────┤
│ 4   │ directeur.achat@ │ /achat/stock │ Ouvre la DA soumise, Vérifier  │ SOURIS-USB → « Oui — dispatch » ; CLAVIER-USB → « Non — à   │
│     │                  │              │ le stock ligne par ligne       │ consulter »                                                 │
├─────┼──────────────────┼──────────────┼────────────────────────────────┼─────────────────────────────────────────────────────────────┤
│ 5   │ directeur.achat@ │ même page    │ Dispatch sur la ligne          │ Sortie de 10 du stock (50 → 40), tracée vers le dépt        │
│     │                  │              │ SOURIS-USB                     │ Informatique ; la ligne CLAVIER-USB bascule en consultation │
└─────┴──────────────────┴──────────────┴────────────────────────────────┴─────────────────────────────────────────────────────────────┘

Module 2 (suite) — Consultation des 3 fournisseurs

┌─────┬────────────────────┬──────────────────────────────────┬────────────────────────────────────────┬───────────────────────────────┐
│  #  │       Compte       │                Où                │                 Action                 │       Résultat attendu        │
├─────┼────────────────────┼──────────────────────────────────┼────────────────────────────────────────┼───────────────────────────────┤
│     │                    │                                  │ Ouvre la consultation → dépose son     │ Offre enregistrée ; F1 ne     │
│ 6   │ contact@f1@        │ /achat/fournisseur/consultations │ pro-forma (prix + délais               │ voit ni les prix ni les noms  │
│     │                    │                                  │ livraison/paiement)                    │ des concurrents               │
├─────┼────────────────────┼──────────────────────────────────┼────────────────────────────────────────┼───────────────────────────────┤
│     │ contact@f2@,       │                                  │ Déposent chacun leur offre avec des    │ Dès la 3ᵉ offre, le système   │
│ 7   │ contact@f3@        │ idem                             │ prix/délais différents                 │ calcule la recommandation     │
│     │                    │                                  │                                        │ (priorité DELAI)              │
├─────┼────────────────────┼──────────────────────────────────┼────────────────────────────────────────┼───────────────────────────────┤
│     │                    │                                  │ Voir le tableau comparatif + alertes   │ Le fournisseur recommandé     │
│ 8   │ directeur.achat@   │ /achat/consultations/{id}        │ de seuil ; essayer de basculer         │ change selon la priorité      │
│     │                    │                                  │ priorité DELAI ↔ MARGE                 │                               │
└─────┴────────────────────┴──────────────────────────────────┴────────────────────────────────────────┴───────────────────────────────┘

Module 3 — Budget (finance) + choix final (DG)

┌─────┬──────────────────────────────┬────────────────────────┬────────────────────────────────────────┐
│  #  │            Compte            │           Où           │                 Action                 │
├─────┼──────────────────────────────┼────────────────────────┼────────────────────────────────────────┤
│ 9   │ finance.achat@ (ou finance@) │ /achat/validation/{id} │ Confirmer le budget                    │
├─────┼──────────────────────────────┼────────────────────────┼────────────────────────────────────────┤
│ 10  │ dg@                          │ /achat/validation/{id} │ Choix du fournisseur + décision finale │
└─────┴──────────────────────────────┴────────────────────────┴────────────────────────────────────────┘

Module 4 — Bon de commande (acheteur)

┌─────┬────────────────────┬──────────────────────────────┬─────────────────────────────────────────────────────────────────────────────┐
│  #  │       Compte       │              Où              │                                   Action                                    │
├─────┼────────────────────┼──────────────────────────────┼─────────────────────────────────────────────────────────────────────────────┤
│ 11  │ acheteur@          │ /achat/commandes/nouveau     │ Rattacher au fournisseur choisi, remplir le BC (engagement), soumettre la   │
│     │                    │                              │ version, puis Envoyer                                                       │
├─────┼────────────────────┼──────────────────────────────┼─────────────────────────────────────────────────────────────────────────────┤
│ 12  │ contact@f{choisi}@ │ /achat/fournisseur/commandes │ Le fournisseur retrouve son bon de commande                                 │
└─────┴────────────────────┴──────────────────────────────┴─────────────────────────────────────────────────────────────────────────────┘

---