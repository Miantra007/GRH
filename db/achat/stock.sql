-- =====================================================================
-- STOCK : données de test (3 articles, 5 mouvements, tous DISPONIBLE)
-- Exécution (APRÈS achat_schema.sql) : psql -U postgres -f stock.sql
-- Il n'y a pas de table « stock » : le stock d'un article est la somme
-- de ses mouvements au statut DISPONIBLE (+ entrée, - sortie).
-- Script ré-exécutable : rien n'est inséré deux fois.
--
-- Tous les mouvements sont des entrées (ENTREE_RECEPTION).
-- Stock attendu après exécution :
--   MP-001  Farine de blé            500 + 250 = 750 KG
--   HMP-001 Rame de papier A4        200 + 100 = 300 PCE
--   HMP-002 Cartouche d'encre noire   50        =  50 PCE
-- =====================================================================
\c grh

-- ---------------------------------------------------------------------
-- 1. Articles
-- ---------------------------------------------------------------------
INSERT INTO article (code, designation, id_type_demande, id_unite)
SELECT t.code, t.designation,
       (SELECT id_type_demande FROM type_demande WHERE libelle = t.type_demande),
       (SELECT id_unite FROM unite_mesure WHERE code = t.unite)
FROM (VALUES ('MP-001',  'Farine de blé',           'MP',  'KG'),
             ('HMP-001', 'Rame de papier A4',       'HMP', 'PCE'),
             ('HMP-002', 'Cartouche d''encre noire', 'HMP', 'PCE')) AS t(code, designation, type_demande, unite)
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------
-- 2. Mouvements de stock : entrées, statut DISPONIBLE
-- ---------------------------------------------------------------------
INSERT INTO mouvement_stock (id_article, id_type_mouvement, id_statut_stock, quantite, date_mouvement, commentaire)
SELECT a.id_article,
       (SELECT id_type_mouvement FROM type_mouvement WHERE libelle = t.type_mouvement),
       (SELECT id_statut_stock FROM statut_stock WHERE libelle = 'DISPONIBLE'),
       t.quantite, t.date_mouvement, t.commentaire
FROM (VALUES ('MP-001',  'ENTREE_RECEPTION', 500, TIMESTAMP '2026-11-02 08:30', 'Entrée farine'),
             ('HMP-001', 'ENTREE_RECEPTION', 200, TIMESTAMP '2026-11-02 08:45', 'Entrée papier A4'),
             ('HMP-002', 'ENTREE_RECEPTION',  50, TIMESTAMP '2026-11-02 09:00', 'Entrée cartouches'),
             ('HMP-001', 'ENTREE_RECEPTION', 100, TIMESTAMP '2026-11-20 14:10', 'Réapprovisionnement papier A4'),
             ('MP-001',  'ENTREE_RECEPTION', 250, TIMESTAMP '2026-12-01 10:15', 'Réapprovisionnement farine'))
     AS t(code, type_mouvement, quantite, date_mouvement, commentaire)
JOIN article a ON a.code = t.code
WHERE NOT EXISTS (SELECT 1 FROM mouvement_stock m WHERE m.commentaire = t.commentaire);
