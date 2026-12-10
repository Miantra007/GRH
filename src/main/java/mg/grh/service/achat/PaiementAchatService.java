package mg.grh.service.achat;

import mg.grh.dto.achat.AffectationPaiementForm;
import mg.grh.dto.achat.PaiementForm;
import mg.grh.dto.achat.AvoirForm;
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
                   ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) - COALESCE(a.avoir_ttc, 0) AS montant_ttc,
                   COALESCE(p.regle, 0)::numeric(15,2) AS montant_regle,
                   ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) - COALESCE(a.avoir_ttc, 0) - COALESCE(p.regle, 0) AS solde,
                   CASE WHEN COALESCE(p.regle, 0) + COALESCE(a.avoir_ttc, 0) = 0 THEN 'À payer' ELSE 'Partiellement payée' END AS statut
            FROM facture_fournisseur f
            JOIN fournisseur fr ON fr.id_fournisseur = f.id_fournisseur
            JOIN facture_ligne fl ON fl.id_facture = f.id_facture
            LEFT JOIN (SELECT id_facture, SUM(montant_affecte) AS regle FROM paiement_facture GROUP BY id_facture) p ON p.id_facture = f.id_facture
            LEFT JOIN (SELECT id_facture, ROUND(SUM(montant_ht * (1 + taux_tva_applique / 100)), 2) AS avoir_ttc FROM avoir_fournisseur WHERE id_facture IS NOT NULL GROUP BY id_facture) a ON a.id_facture = f.id_facture
            WHERE f.annulee = FALSE AND f.id_statut_rapprochement IN (2, 4)
              AND f.id_statut_paiement IN (1, 2)
              AND EXISTS (SELECT 1 FROM bon_reception br JOIN statut_br sbr ON sbr.id_statut_br = br.id_statut_br
                          WHERE br.id_bc = f.id_bc AND br.id_bl IS NOT NULL AND sbr.libelle = 'VALIDE')
            GROUP BY f.id_facture, fr.nom, p.regle, a.avoir_ttc
            HAVING ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) - COALESCE(a.avoir_ttc, 0) > COALESCE(p.regle, 0)
            ORDER BY f.date_echeance NULLS LAST, f.date_facture, f.id_facture
            """);
    }

    public List<Map<String, Object>> modesPaiement() {
        return jdbc.queryForList("SELECT id_mode_paiement, libelle FROM mode_paiement ORDER BY id_mode_paiement");
    }

    public List<Map<String, Object>> historique() {
        return jdbc.queryForList("""
            SELECT p.id_paiement, p.numero, p.date_paiement, p.montant, p.justificatif_path, m.libelle AS mode,
                   fr.nom AS fournisseur, p.reference, r.email AS responsable
            FROM paiement p JOIN mode_paiement m ON m.id_mode_paiement = p.id_mode_paiement
            JOIN fournisseur fr ON fr.id_fournisseur = p.id_fournisseur
            JOIN responsable r ON r.id_responsable = p.id_responsable
            ORDER BY p.date_paiement DESC, p.id_paiement DESC LIMIT 50
            """);
    }

    public String justificatif(Integer paiementId) {
        return jdbc.query("SELECT justificatif_path FROM paiement WHERE id_paiement = ?", rs ->
                rs.next() ? rs.getString(1) : null, paiementId);
    }

    @Transactional
    public void enregistrer(PaiementForm form, int idResponsable, String justificatifPath) {
        if (justificatifPath == null || justificatifPath.isBlank()) throw new IllegalArgumentException("Le justificatif du paiement est obligatoire.");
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
                + "AND f.annulee = FALSE AND f.id_statut_rapprochement IN (2, 4) "
                + "AND EXISTS (SELECT 1 FROM bon_reception br JOIN statut_br sbr ON sbr.id_statut_br = br.id_statut_br "
                + "WHERE br.id_bc = f.id_bc AND br.id_bl IS NOT NULL AND sbr.libelle = 'VALIDE') ORDER BY f.id_facture FOR UPDATE";
        List<Integer> lockedIds = jdbc.queryForList(lockSql, Integer.class, ids.toArray());
        if (lockedIds.size() != allocations.size()) throw new IllegalArgumentException("Une facture sélectionnée est absente, annulée, bloquée ou non validée.");
        String totalsSql = """
            SELECT f.id_facture, f.id_fournisseur,
                   ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) AS total_ttc,
                   COALESCE((SELECT SUM(pf.montant_affecte) FROM paiement_facture pf WHERE pf.id_facture = f.id_facture), 0) AS deja_paye,
                   COALESCE((SELECT ROUND(SUM(a.montant_ht * (1 + a.taux_tva_applique / 100)), 2) FROM avoir_fournisseur a WHERE a.id_facture = f.id_facture), 0) AS avoir_ttc
            FROM facture_fournisseur f JOIN facture_ligne fl ON fl.id_facture = f.id_facture
            WHERE f.id_facture IN (
            """ + placeholders + ") GROUP BY f.id_facture";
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
            BigDecimal solde = ((BigDecimal) row.get("total_ttc")).subtract((BigDecimal) row.get("deja_paye"))
                    .subtract((BigDecimal) row.get("avoir_ttc")).setScale(2, RoundingMode.HALF_UP);
            BigDecimal montant = allocations.get(id);
            if (solde.signum() <= 0 || montant.compareTo(solde) > 0) throw new IllegalArgumentException("Le montant affecté dépasse le solde de la facture " + id + ".");
            soldes.put(id, solde);
            total = total.add(montant);
        }

        Integer idPaiement = jdbc.queryForObject("""
            INSERT INTO paiement (numero, id_fournisseur, date_paiement, montant, id_mode_paiement, reference, id_responsable, justificatif_path)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id_paiement
            """, Integer.class, "PAI-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT), fournisseur,
                form.getDatePaiement(), total, form.getIdModePaiement(), blankToNull(form.getReference()), idResponsable, justificatifPath);
        for (var allocation : allocations.entrySet()) {
            jdbc.update("INSERT INTO paiement_facture (id_paiement, id_facture, id_fournisseur, montant_affecte) VALUES (?, ?, ?, ?)",
                    idPaiement, allocation.getKey(), fournisseur, allocation.getValue());
            BigDecimal reste = soldes.get(allocation.getKey()).subtract(allocation.getValue());
            jdbc.update("UPDATE facture_fournisseur SET id_statut_paiement = ? WHERE id_facture = ?", reste.signum() == 0 ? 3 : 2, allocation.getKey());
        }
    }

    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public List<Map<String, Object>> avoirs(Integer factureId) {
        return jdbc.queryForList("""
            SELECT a.id_avoir, a.numero, a.montant_ht,
                   ROUND(a.montant_ht * a.taux_tva_applique / 100, 2) AS montant_tva,
                   ROUND(a.montant_ht * (1 + a.taux_tva_applique / 100), 2) AS montant_ttc,
                   a.date_avoir, a.motif, a.document_path, r.email AS responsable
            FROM avoir_fournisseur a JOIN responsable r ON r.id_responsable = a.id_responsable
            WHERE a.id_facture = ? ORDER BY a.date_avoir DESC, a.id_avoir DESC
            """, factureId);
    }

    @Transactional
    public void enregistrerAvoir(Integer factureId, AvoirForm form, Integer financeId, String documentPath) {
        if (form == null || form.getNumero() == null || form.getNumero().isBlank() || form.getNumero().trim().length() > 30)
            throw new IllegalArgumentException("Le numéro de l'avoir est obligatoire (30 caractères maximum).");
        if (form.getMontantHt() == null || form.getMontantHt().signum() <= 0)
            throw new IllegalArgumentException("Le montant HT de l'avoir doit être positif.");
        if (form.getDateAvoir() == null || form.getDateAvoir().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La date de l'avoir est obligatoire et ne peut pas être dans le futur.");
        if (documentPath == null || documentPath.isBlank()) throw new IllegalArgumentException("Le PDF original de l'avoir est obligatoire.");
        if (form.getMotif() != null && form.getMotif().length() > 255) throw new IllegalArgumentException("Le motif est limité à 255 caractères.");
        Integer fournisseur = jdbc.query("SELECT id_fournisseur FROM facture_fournisseur WHERE id_facture = ? AND annulee = FALSE FOR UPDATE",
                rs -> rs.next() ? rs.getInt(1) : null, factureId);
        if (fournisseur == null) throw new IllegalArgumentException("Facture absente ou annulée.");
        if (form.getTauxTvaId() == null) throw new IllegalArgumentException("Choisissez le taux de TVA de l'avoir.");
        Map<String, Object> rate = jdbc.queryForMap("SELECT taux, date_debut, date_fin FROM taux_tva WHERE id_taux_tva = ?", form.getTauxTvaId());
        LocalDate start = ((java.sql.Date) rate.get("date_debut")).toLocalDate();
        LocalDate end = rate.get("date_fin") == null ? null : ((java.sql.Date) rate.get("date_fin")).toLocalDate();
        if (start.isAfter(form.getDateAvoir()) || (end != null && end.isBefore(form.getDateAvoir())))
            throw new IllegalArgumentException("Le taux de TVA n'était pas en vigueur à la date de l'avoir.");
        BigDecimal taux = (BigDecimal) rate.get("taux");
        BigDecimal avoirTtc = form.getMontantHt().multiply(BigDecimal.ONE.add(taux.divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP))).setScale(2, RoundingMode.HALF_UP);
        Map<String, Object> totals = jdbc.queryForMap("""
            SELECT ROUND(SUM(fl.quantite_facturee * fl.prix_unitaire * (1 + fl.taux_tva_applique / 100)), 2) AS total,
                   COALESCE((SELECT SUM(pf.montant_affecte) FROM paiement_facture pf WHERE pf.id_facture = f.id_facture), 0) AS paye,
                   COALESCE((SELECT ROUND(SUM(a.montant_ht * (1 + a.taux_tva_applique / 100)), 2) FROM avoir_fournisseur a WHERE a.id_facture = f.id_facture), 0) AS avoir
            FROM facture_fournisseur f JOIN facture_ligne fl ON fl.id_facture = f.id_facture
            WHERE f.id_facture = ? GROUP BY f.id_facture
            """, factureId);
        BigDecimal solde = ((BigDecimal) totals.get("total")).subtract((BigDecimal) totals.get("paye")).subtract((BigDecimal) totals.get("avoir"));
        if (avoirTtc.compareTo(solde) > 0) throw new IllegalArgumentException("Le montant TTC de l'avoir dépasse le solde restant de la facture.");
        jdbc.update("""
            INSERT INTO avoir_fournisseur (numero, id_fournisseur, id_facture, montant_ht, id_taux_tva,
                taux_tva_applique, date_avoir, motif, id_responsable, document_path)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """, form.getNumero().trim(), fournisseur, factureId, form.getMontantHt(), form.getTauxTvaId(), taux,
                form.getDateAvoir(), blankToNull(form.getMotif()), financeId, documentPath);
        BigDecimal reste = solde.subtract(avoirTtc);
        boolean dejaPaye = ((BigDecimal) totals.get("paye")).signum() > 0;
        jdbc.update("UPDATE facture_fournisseur SET id_statut_paiement = ? WHERE id_facture = ?",
                reste.signum() == 0 ? 3 : (dejaPaye || ((BigDecimal) totals.get("avoir")).signum() > 0 ? 2 : 1), factureId);
    }
}
