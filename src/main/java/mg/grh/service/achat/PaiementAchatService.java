package mg.grh.service.achat;

import mg.grh.dto.achat.AffectationPaiementForm;
import mg.grh.dto.achat.PaiementForm;
import mg.grh.dto.achat.SituationFacture;
import mg.grh.model.achat.FactureFournisseur;
import mg.grh.repository.achat.FactureFournisseurRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Year;
import java.util.*;

/**
 * Étape 14 : paiement des factures fournisseurs.
 *
 * Corrections par rapport à l'ancienne version :
 *  - le fournisseur est le compte responsable (plus de table fournisseur) ;
 *  - plus aucun identifiant de statut écrit en dur (2, 4...) : les statuts sont lus par leur code ;
 *  - le statut de paiement (A_PAYER, PARTIELLEMENT_PAYEE, SOLDEE) est CALCULÉ à partir des paiements
 *    et des avoirs, il n'est plus stocké ni mis à jour à la main ;
 *  - une facture bloquée par le rapprochement n'est pas payable du tout, il faut d'abord la régulariser ;
 *  - le numéro de paiement suit la numérotation des pièces (PAI-ANNEE-00001) au lieu d'un fragment d'UUID.
 * Les règles conservées : justificatif obligatoire, date non future, un seul fournisseur par paiement,
 * montant affecté plafonné au montant payable, verrouillage des factures (FOR UPDATE).
 */
@Service
public class PaiementAchatService {

    private final JdbcTemplate jdbc;
    private final FactureFournisseurRepository factures;
    private final FactureAchatService factureService;
    private final JournalAchatService journal;

    public PaiementAchatService(JdbcTemplate jdbc, FactureFournisseurRepository factures, FactureAchatService factureService,
            JournalAchatService journal) {
        this.jdbc = jdbc; this.factures = factures; this.factureService = factureService; this.journal = journal;
    }

    /** Factures ayant un montant payable : conformes ou acceptées en exception, et non soldées. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> facturesAPayer() {
        List<Map<String, Object>> r = new ArrayList<>();
        for (FactureFournisseur f : factures.findAllByOrderByIdDesc()) {
            if (!f.estPayable()) continue;
            BigDecimal payable = factureService.payable(f);
            if (payable.signum() <= 0) continue;
            SituationFacture s = factureService.situation(f);
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id_facture", f.getId());
            m.put("numero_interne", f.getNumeroInterne());
            m.put("numero_facture", f.getNumeroFacture());
            m.put("date_echeance", f.getDateEcheance());
            m.put("fournisseur", f.getFournisseur().getEmail());
            m.put("statut_controle", f.getStatutControle().getCode());
            m.put("montant_ttc", s.getMontantTtc());
            m.put("avoirs", s.getAvoirsTtc());
            m.put("montant_regle", s.getPaye());
            m.put("solde", s.getReste());
            m.put("payable", payable);
            m.put("statut", s.getStatutPaiement());
            r.add(m);
        }
        r.sort(Comparator.comparing(m -> (LocalDate) m.get("date_echeance"), Comparator.nullsLast(Comparator.naturalOrder())));
        return r;
    }

    /** Factures bloquées par le rapprochement à trois pièces : affichées, mais aucun paiement possible. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> facturesBloquees() {
        List<Map<String, Object>> r = new ArrayList<>();
        for (FactureFournisseur f : factures.findAllByOrderByIdDesc()) {
            if (!f.estStatut("BLOQUEE")) continue;
            SituationFacture s = factureService.situation(f);
            if (s.getReste().signum() <= 0) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id_facture", f.getId());
            m.put("numero_interne", f.getNumeroInterne());
            m.put("numero_facture", f.getNumeroFacture());
            m.put("fournisseur", f.getFournisseur().getEmail());
            m.put("montant_ttc", s.getMontantTtc());
            m.put("solde", s.getReste());
            m.put("conteste", factureService.rapprochement(f).getMontantConteste());
            m.put("motif", f.getMotifBlocage());
            r.add(m);
        }
        return r;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> modesPaiement() {
        return jdbc.queryForList("SELECT id_mode_paiement, code, libelle FROM ref_paiement_mode_paiement ORDER BY id_mode_paiement");
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> historique() {
        return jdbc.queryForList("""
            SELECT p.id_paiement, p.numero, p.date_paiement, p.montant, p.justificatif, m.libelle AS mode,
                   fr.email AS fournisseur, p.reference, r.email AS responsable,
                   (SELECT string_agg(f.numero_interne, ', ' ORDER BY f.id_facture) FROM paiement_facture pf
                      JOIN facture_fournisseur f ON f.id_facture = pf.id_facture WHERE pf.id_paiement = p.id_paiement) AS factures
            FROM paiement p JOIN ref_paiement_mode_paiement m ON m.id_mode_paiement = p.id_mode_paiement
            JOIN responsable fr ON fr.id_responsable = p.id_fournisseur
            JOIN responsable r ON r.id_responsable = p.id_responsable
            ORDER BY p.date_paiement DESC, p.id_paiement DESC LIMIT 50
            """);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> paiementsDuFournisseur(Integer fournisseurId) {
        return jdbc.queryForList("""
            SELECT p.numero, p.date_paiement, p.montant, p.reference, m.libelle AS mode
            FROM paiement p JOIN ref_paiement_mode_paiement m ON m.id_mode_paiement = p.id_mode_paiement
            WHERE p.id_fournisseur = ? ORDER BY p.date_paiement DESC, p.id_paiement DESC""", fournisseurId);
    }

    @Transactional(readOnly = true)
    public String justificatif(Long paiementId) {
        return jdbc.query("SELECT justificatif FROM paiement WHERE id_paiement = ?", rs -> rs.next() ? rs.getString(1) : null, paiementId);
    }

    @Transactional
    public String enregistrer(PaiementForm form, int idResponsable, String justificatif) {
        if (justificatif == null || justificatif.isBlank()) throw new IllegalArgumentException("Le justificatif du paiement est obligatoire.");
        if (form.getDatePaiement() == null || form.getDatePaiement().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La date du paiement est obligatoire et ne peut pas être dans le futur.");
        if (form.getIdModePaiement() == null
                || jdbc.queryForList("SELECT 1 FROM ref_paiement_mode_paiement WHERE id_mode_paiement = ?", form.getIdModePaiement()).isEmpty())
            throw new IllegalArgumentException("Choisissez un mode de paiement valide.");
        Map<Long, BigDecimal> allocations = new TreeMap<>();
        if (form.getAffectations() != null) for (AffectationPaiementForm a : form.getAffectations()) {
            if (a == null || a.getIdFacture() == null || a.getMontant() == null || a.getMontant().signum() <= 0) continue;
            if (a.getMontant().scale() > 2) throw new IllegalArgumentException("Les montants ont au plus deux décimales.");
            allocations.merge(a.getIdFacture(), a.getMontant().setScale(2, RoundingMode.UNNECESSARY), BigDecimal::add);
        }
        if (allocations.isEmpty()) throw new IllegalArgumentException("Saisissez un montant pour au moins une facture.");

        // Verrou des factures concernées pour éviter deux paiements concurrents du même solde.
        String marques = String.join(",", Collections.nCopies(allocations.size(), "?"));
        List<Long> verrouillees = jdbc.queryForList("SELECT id_facture FROM facture_fournisseur WHERE id_facture IN (" + marques + ") ORDER BY id_facture FOR UPDATE",
                Long.class, allocations.keySet().toArray());
        if (verrouillees.size() != allocations.size()) throw new IllegalArgumentException("Une facture sélectionnée est introuvable.");

        Integer fournisseur = null;
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, BigDecimal> e : allocations.entrySet()) {
            FactureFournisseur f = factureService.facture(e.getKey());
            if (fournisseur != null && !fournisseur.equals(f.getFournisseur().getId()))
                throw new IllegalArgumentException("Un paiement ne peut régler que les factures d'un même fournisseur.");
            fournisseur = f.getFournisseur().getId();
            if (f.estStatut("BLOQUEE"))
                throw new IllegalArgumentException("La facture " + f.getNumeroInterne() + " est bloquée par le rapprochement BC / BR / facture : "
                        + "aucun paiement n'est possible avant sa régularisation.");
            BigDecimal payable = factureService.payable(f);
            if (payable.signum() <= 0) throw new IllegalArgumentException("La facture " + f.getNumeroInterne() + " n'est pas payable (contrôle non conforme ou soldée).");
            if (e.getValue().compareTo(payable) > 0)
                throw new IllegalArgumentException("Le montant affecté à " + f.getNumeroInterne() + " dépasse le montant payable (" + payable.toPlainString() + " Ar).");
            total = total.add(e.getValue());
        }

        Long idPaiement = jdbc.queryForObject("""
            INSERT INTO paiement (numero, id_fournisseur, date_paiement, montant, id_mode_paiement, reference, justificatif, id_responsable)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id_paiement
            """, Long.class, NumeroAchat.temporaire(), fournisseur, form.getDatePaiement(), total, form.getIdModePaiement(),
                blankToNull(form.getReference()), justificatif, idResponsable);
        String numero = NumeroAchat.numero("PAI", idPaiement);
        jdbc.update("UPDATE paiement SET numero = ? WHERE id_paiement = ?", numero, idPaiement);
        for (Map.Entry<Long, BigDecimal> e : allocations.entrySet()) {
            jdbc.update("INSERT INTO paiement_facture (id_paiement, id_facture, montant_affecte) VALUES (?, ?, ?)", idPaiement, e.getKey(), e.getValue());
            FactureFournisseur f = factureService.facture(e.getKey());
            SituationFacture s = factureService.situation(f);
            journal.historiser(FactureAchatService.ENTITE, e.getKey(), "PAIEMENT", idResponsable, numero + " : " + e.getValue().toPlainString()
                    + " Ar — reste dû " + s.getReste().toPlainString() + " Ar (" + s.getStatutPaiement() + ")");
        }
        journal.notifierFournisseur(fournisseur, "Paiement " + numero, "Un paiement de " + total.toPlainString() + " Ar a été effectué.", "/achat/fournisseur/factures");
        return numero;
    }

    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
}
