package mg.grh.service.achat;

import mg.grh.dto.achat.AffectationPaiementForm;
import mg.grh.dto.achat.PaiementForm;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

@Service
public class PaiementAchatService {
    private final JdbcTemplate jdbc;

    public PaiementAchatService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    public List<Map<String, Object>> facturesAPayer() {
        return jdbc.queryForList("""
            SELECT f.id_facture, f.numero_interne, f.numero_facture, f.date_echeance,
                   f.id_fournisseur, fr.nom AS fournisseur,
                   ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) AS montant_ttc,
                   COALESCE(p.regle, 0)::numeric(15,2) AS montant_regle,
                   ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) - COALESCE(p.regle, 0) AS solde,
                   CASE WHEN COALESCE(p.regle, 0) = 0 THEN 'À payer' ELSE 'Partiellement payée' END AS statut
            FROM facture_fournisseur f
            JOIN fournisseur fr ON fr.id_fournisseur = f.id_fournisseur
            JOIN facture_ligne fl ON fl.id_facture = f.id_facture
            LEFT JOIN (SELECT id_facture, SUM(montant_affecte) AS regle FROM paiement_facture GROUP BY id_facture) p ON p.id_facture = f.id_facture
            WHERE f.annulee = FALSE AND f.id_statut_rapprochement IN (2, 4)
              AND f.id_statut_paiement IN (1, 2)
            GROUP BY f.id_facture, fr.nom, p.regle
            HAVING ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) > COALESCE(p.regle, 0)
            ORDER BY f.date_echeance NULLS LAST, f.date_facture, f.id_facture
            """);
    }

    public List<Map<String, Object>> modesPaiement() {
        return jdbc.queryForList("SELECT id_mode_paiement, libelle FROM mode_paiement ORDER BY id_mode_paiement");
    }

    public List<Map<String, Object>> historique() {
        return jdbc.queryForList("""
            SELECT p.id_paiement, p.numero, p.date_paiement, p.montant, m.libelle AS mode,
                   fr.nom AS fournisseur, p.reference, r.email AS responsable
            FROM paiement p JOIN mode_paiement m ON m.id_mode_paiement = p.id_mode_paiement
            JOIN fournisseur fr ON fr.id_fournisseur = p.id_fournisseur
            JOIN responsable r ON r.id_responsable = p.id_responsable
            ORDER BY p.date_paiement DESC, p.id_paiement DESC LIMIT 50
            """);
    }

    @Transactional
    public void enregistrer(PaiementForm form, int idResponsable) {
        if (form.getDatePaiement() == null || form.getDatePaiement().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La date du paiement est obligatoire et ne peut pas être dans le futur.");
        if (form.getIdModePaiement() == null || jdbc.queryForList("SELECT 1 FROM mode_paiement WHERE id_mode_paiement = ?", form.getIdModePaiement()).isEmpty())
            throw new IllegalArgumentException("Choisissez un mode de paiement valide.");
        Map<Integer, BigDecimal> allocations = new LinkedHashMap<>();
        if (form.getAffectations() != null) for (AffectationPaiementForm a : form.getAffectations()) {
            if (a == null || a.getIdFacture() == null || a.getMontant() == null || a.getMontant().signum() <= 0) continue;
            BigDecimal normalized = a.getMontant().setScale(2, RoundingMode.UNNECESSARY);
            allocations.merge(a.getIdFacture(), normalized, BigDecimal::add);
        }
        if (allocations.isEmpty()) throw new IllegalArgumentException("Saisissez un montant pour au moins une facture.");

        List<Integer> ids = allocations.keySet().stream().sorted().toList();
        String placeholders = String.join(",", Collections.nCopies(ids.size(), "?"));
        String lockSql = "SELECT f.id_facture FROM facture_fournisseur f WHERE f.id_facture IN (" + placeholders + ") "
                + "AND f.annulee = FALSE AND f.id_statut_rapprochement IN (2, 4) ORDER BY f.id_facture FOR UPDATE";
        List<Integer> lockedIds = jdbc.queryForList(lockSql, Integer.class, ids.toArray());
        if (lockedIds.size() != allocations.size()) throw new IllegalArgumentException("Une facture sélectionnée est absente, annulée, bloquée ou non validée.");
        String totalsSql = """
            SELECT f.id_facture, f.id_fournisseur,
                   ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) AS total_ttc,
                   COALESCE((SELECT SUM(pf.montant_affecte) FROM paiement_facture pf WHERE pf.id_facture = f.id_facture), 0) AS deja_paye
            FROM facture_fournisseur f JOIN facture_ligne fl ON fl.id_facture = f.id_facture
            WHERE f.id_facture IN (""" + placeholders + ") GROUP BY f.id_facture
            """;
        List<Map<String, Object>> locked = jdbc.queryForList(totalsSql, ids.toArray());
        if (locked.size() != allocations.size()) throw new IllegalArgumentException("Une facture sélectionnée est absente, annulée, bloquée ou non validée.");
        Integer fournisseur = null;
        BigDecimal total = BigDecimal.ZERO;
        Map<Integer, BigDecimal> soldes = new HashMap<>();
        for (Map<String, Object> row : locked) {
            int id = ((Number) row.get("id_facture")).intValue();
            int idFournisseur = ((Number) row.get("id_fournisseur")).intValue();
            if (fournisseur != null && !fournisseur.equals(idFournisseur)) throw new IllegalArgumentException("Un paiement ne peut être affecté qu'aux factures d'un même fournisseur.");
            fournisseur = idFournisseur;
            BigDecimal solde = ((BigDecimal) row.get("total_ttc")).subtract((BigDecimal) row.get("deja_paye")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal montant = allocations.get(id);
            if (solde.signum() <= 0 || montant.compareTo(solde) > 0) throw new IllegalArgumentException("Le montant affecté dépasse le solde de la facture " + id + ".");
            soldes.put(id, solde);
            total = total.add(montant);
        }

        Integer idPaiement = jdbc.queryForObject("""
            INSERT INTO paiement (numero, id_fournisseur, date_paiement, montant, id_mode_paiement, reference, id_responsable)
            VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id_paiement
            """, Integer.class, "PAI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT), fournisseur,
                form.getDatePaiement(), total, form.getIdModePaiement(), blankToNull(form.getReference()), idResponsable);
        for (var allocation : allocations.entrySet()) {
            jdbc.update("INSERT INTO paiement_facture (id_paiement, id_facture, id_fournisseur, montant_affecte) VALUES (?, ?, ?, ?)",
                    idPaiement, allocation.getKey(), fournisseur, allocation.getValue());
            BigDecimal reste = soldes.get(allocation.getKey()).subtract(allocation.getValue());
            jdbc.update("UPDATE facture_fournisseur SET id_statut_paiement = ? WHERE id_facture = ?", reste.signum() == 0 ? 3 : 2, allocation.getKey());
        }
    }

    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
