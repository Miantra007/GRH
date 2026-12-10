package mg.grh.service.achat;

import mg.grh.dto.achat.*;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.model.achat.ref.StatutControleFacture;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.BonCommandeRepository;
import mg.grh.repository.achat.BonReceptionRepository;
import mg.grh.repository.achat.FactureFournisseurRepository;
import mg.grh.repository.achat.ReclamationRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Étape 13 : facture fournisseur et rapprochement à trois pièces.
 * L'entreprise ne fabrique pas la facture : le Financier enregistre la facture officielle reçue
 * (numéro, date, lignes, PDF original) puis le système compare, ligne par ligne :
 *   1. BC : ce qui a été commandé (prix, TVA) ;
 *   2. BR : ce qui a été reçu CONFORME (accepté + surplus accepté - défauts réclamés), moins ce qui est déjà facturé ;
 *   3. la facture : ce qui est facturé ; les avoirs enregistrés couvrent la partie contestée.
 * Une facture qui facture plus que le reçu conforme (ex. 10 facturées pour 7 reçues) est BLOQUEE :
 * seule la partie non contestée peut être payée tant que l'écart n'est pas régularisé.
 */
@Service
public class FactureAchatService {

    public static final String ENTITE = "FACTURE";
    private static final BigDecimal CENT = BigDecimal.valueOf(100);
    private static final BigDecimal TOLERANCE_ARRONDI = new BigDecimal("0.01");

    private final FactureFournisseurRepository factures;
    private final BonCommandeRepository bonsCommande;
    private final BonReceptionRepository receptions;
    private final ReclamationRepository reclamations;
    private final ResponsableRepository responsables;
    private final QuantitesAchatService quantites;
    private final ReclamationAchatService reclamationService;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;
    private final JdbcTemplate jdbc;

    public FactureAchatService(FactureFournisseurRepository factures, BonCommandeRepository bonsCommande, BonReceptionRepository receptions,
            ReclamationRepository reclamations, ResponsableRepository responsables, QuantitesAchatService quantites,
            ReclamationAchatService reclamationService, ReferenceAchatService refs, JournalAchatService journal, JdbcTemplate jdbc) {
        this.factures = factures; this.bonsCommande = bonsCommande; this.receptions = receptions; this.reclamations = reclamations;
        this.responsables = responsables; this.quantites = quantites; this.reclamationService = reclamationService;
        this.refs = refs; this.journal = journal; this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public FactureFournisseur facture(Long id) { return factures.findById(id).orElseThrow(() -> new ResourceNotFoundException("Facture introuvable.")); }

    @Transactional(readOnly = true)
    public List<FactureFournisseur> factures() { return factures.findAllByOrderByIdDesc(); }

    @Transactional(readOnly = true)
    public List<FactureFournisseur> facturesDuFournisseur(Integer fournisseurId) { return factures.findByFournisseurIdOrderByIdDesc(fournisseurId); }

    @Transactional(readOnly = true)
    public List<FactureFournisseur> facturesDe(Long bcId) { return factures.findByBonCommandeIdOrderByIdAsc(bcId); }

    /** BC ayant au moins une réception validée : une facture peut y être rapprochée. */
    @Transactional(readOnly = true)
    public List<BonCommande> commandesFacturables() {
        return bonsCommande.findAllByOrderByIdDesc().stream().filter(bc -> !bc.estStatut("ANNULE"))
                .filter(bc -> receptions.existsByBonCommandeIdAndStatutCode(bc.getId(), "VALIDE")).toList();
    }

    @Transactional(readOnly = true)
    public BonCommande commande(Long id) { return bonsCommande.findById(id).orElseThrow(() -> new ResourceNotFoundException("Bon de commande introuvable.")); }

    /** Pré-remplissage : pour chaque ligne du BC, la quantité reçue conforme non encore facturée. */
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> facturables(BonCommande bc) {
        Map<Long, BigDecimal> r = new LinkedHashMap<>();
        bc.getLignes().forEach(l -> r.put(l.getId(), quantites.conforme(l).subtract(quantites.dejaFacturee(l.getId(), null)).max(BigDecimal.ZERO)));
        return r;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> avoirs(Long factureId) {
        return jdbc.queryForList("""
            SELECT a.*, ROUND(a.montant_ht, 2) + ROUND(a.montant_ht * a.taux_tva / 100, 2) AS montant_ttc, r.numero AS reclamation
            FROM avoir_fournisseur a LEFT JOIN reclamation r ON r.id_reclamation = a.id_reclamation
            WHERE a.id_facture = ? ORDER BY a.date_avoir, a.id_avoir""", factureId);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> paiements(Long factureId) {
        return jdbc.queryForList("""
            SELECT p.id_paiement, p.numero, p.date_paiement, p.reference, pf.montant_affecte, m.libelle AS mode, r.email AS responsable
            FROM paiement_facture pf JOIN paiement p ON p.id_paiement = pf.id_paiement
            JOIN ref_paiement_mode_paiement m ON m.id_mode_paiement = p.id_mode_paiement
            JOIN responsable r ON r.id_responsable = p.id_responsable
            WHERE pf.id_facture = ? ORDER BY p.date_paiement, p.id_paiement""", factureId);
    }

    /** Montant dû = TTC - avoirs - paiements ; statut de paiement calculé (jamais stocké). */
    @Transactional(readOnly = true)
    public SituationFacture situation(FactureFournisseur f) {
        BigDecimal ttc = f.getMontantTtc();
        BigDecimal avoirs = jdbc.queryForObject("SELECT COALESCE(SUM(ROUND(montant_ht, 2) + ROUND(montant_ht * taux_tva / 100, 2)), 0) "
                + "FROM avoir_fournisseur WHERE id_facture = ?", BigDecimal.class, f.getId());
        BigDecimal paye = jdbc.queryForObject("SELECT COALESCE(SUM(montant_affecte), 0) FROM paiement_facture WHERE id_facture = ?",
                BigDecimal.class, f.getId());
        BigDecimal reste = ttc.subtract(avoirs).subtract(paye).max(BigDecimal.ZERO);
        String statut = reste.signum() == 0 ? "SOLDEE" : paye.signum() > 0 ? "PARTIELLEMENT_PAYEE" : "A_PAYER";
        return new SituationFacture(ttc, avoirs, paye, reste, statut);
    }

    /** Montant payable maintenant : le reste dû, ou pour une facture bloquée la seule partie non contestée. */
    @Transactional(readOnly = true)
    public BigDecimal payable(FactureFournisseur f) {
        SituationFacture s = situation(f);
        if (f.estPayable()) return s.getReste();
        if (!f.estStatut("BLOQUEE")) return BigDecimal.ZERO;
        ResultatRapprochement r = rapprochement(f);
        BigDecimal nonConteste = r.getMontantTtc().subtract(r.getMontantConteste()).subtract(s.getPaye());
        return nonConteste.min(s.getReste()).max(BigDecimal.ZERO);
    }

    // ------------------------------------------------------------------ rapprochement

    @Transactional(readOnly = true)
    public ResultatRapprochement rapprochement(FactureFournisseur f) {
        List<LigneRapprochement> lignes = new ArrayList<>();
        BigDecimal conteste = BigDecimal.ZERO;
        List<String> motifs = new ArrayList<>();
        for (FactureLigne fl : f.getLignes()) {
            BcLigne bcl = fl.getBcLigne();
            BigDecimal conforme = quantites.conforme(bcl);
            BigDecimal deja = quantites.dejaFacturee(bcl.getId(), f.getId());
            BigDecimal facturable = conforme.subtract(deja).max(BigDecimal.ZERO);
            BigDecimal ecartQte = fl.getQuantiteFacturee().subtract(facturable).max(BigDecimal.ZERO);
            boolean alertePrix = fl.getPrixUnitaire().compareTo(bcl.getPrixUnitaire()) > 0;
            boolean alerteTva = fl.getTauxTva().compareTo(bcl.getTauxTva()) != 0;
            BigDecimal qteAcceptee = fl.getQuantiteFacturee().min(facturable);
            BigDecimal htAccepte = qteAcceptee.multiply(fl.getPrixUnitaire().min(bcl.getPrixUnitaire())).setScale(2, RoundingMode.HALF_UP);
            BigDecimal ttcAccepte = htAccepte.add(htAccepte.multiply(fl.getTauxTva().min(bcl.getTauxTva())).divide(CENT, 2, RoundingMode.HALF_UP));
            BigDecimal ttcFacture = fl.getMontantHt().add(fl.getMontantTva());
            BigDecimal montantConteste = ttcFacture.subtract(ttcAccepte).max(BigDecimal.ZERO);
            conteste = conteste.add(montantConteste);
            String article = bcl.getArticle().getDesignation();
            if (ecartQte.signum() > 0) motifs.add(article + " : " + fmt(fl.getQuantiteFacturee()) + " facturé(s) pour " + fmt(facturable)
                    + " reçu(s) conforme(s) non encore facturé(s)");
            if (alertePrix) motifs.add(article + " : prix facturé " + fl.getPrixUnitaire().toPlainString() + " > prix du BC " + bcl.getPrixUnitaire().toPlainString());
            if (alerteTva) motifs.add(article + " : TVA " + fl.getTauxTva().toPlainString() + " % ≠ TVA du BC " + bcl.getTauxTva().toPlainString() + " %");
            lignes.add(new LigneRapprochement(fl, bcl.getQuantite(), conforme, deja, facturable, bcl.getPrixUnitaire(), bcl.getTauxTva(),
                    ecartQte, alertePrix, alerteTva, montantConteste));
        }
        BigDecimal avoirs = jdbc.queryForObject("SELECT COALESCE(SUM(ROUND(montant_ht, 2) + ROUND(montant_ht * taux_tva / 100, 2)), 0) "
                + "FROM avoir_fournisseur WHERE id_facture = ?", BigDecimal.class, f.getId());
        boolean conforme = conteste.subtract(avoirs).compareTo(TOLERANCE_ARRONDI) <= 0;
        String motif = conforme ? null : String.join(" ; ", motifs) + ". Montant contesté : " + conteste.toPlainString()
                + " Ar (avoirs : " + avoirs.toPlainString() + " Ar).";
        return new ResultatRapprochement(lignes, f.getMontantTtc(), conteste, avoirs, conforme, motif);
    }

    // ------------------------------------------------------------------ actions

    @Transactional
    public FactureFournisseur enregistrer(FactureForm form, String pdf, Integer financeId) {
        BonCommande bc = commande(form.getBcId());
        if (bc.estStatut("ANNULE")) throw new IllegalStateException("Ce BC est annulé.");
        if (form.getNumeroFacture() == null || form.getNumeroFacture().isBlank()) throw new IllegalArgumentException("Le numéro de la facture fournisseur est obligatoire.");
        if (factures.existsByFournisseurIdAndNumeroFactureIgnoreCase(bc.getFournisseur().getId(), form.getNumeroFacture().trim()))
            throw new IllegalArgumentException("Cette facture est déjà enregistrée pour ce fournisseur.");
        if (form.getDateFacture() == null || form.getDateFacture().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La date de facture est obligatoire et ne peut pas être future.");
        LocalDate echeance = form.getDateEcheance() != null ? form.getDateEcheance()
                : form.getDateFacture().plusDays(bc.getDelaiPaiementJours() == null ? 0 : bc.getDelaiPaiementJours());
        if (echeance.isBefore(form.getDateFacture())) throw new IllegalArgumentException("L'échéance ne peut pas précéder la date de facture.");
        if (pdf == null) throw new IllegalArgumentException("Le PDF original de la facture est obligatoire.");

        FactureFournisseur f = new FactureFournisseur();
        f.setNumeroInterne(NumeroAchat.temporaire());
        f.setNumeroFacture(form.getNumeroFacture().trim());
        f.setFournisseur(bc.getFournisseur());
        f.setBonCommande(bc);
        f.setDateFacture(form.getDateFacture());
        f.setDateEcheance(echeance);
        f.setFichierPdf(pdf);
        f.setStatutControle(refs.ref(StatutControleFacture.class, "A_CONTROLER"));
        f.setComptable(responsable(financeId));
        Map<Long, BcLigne> lignesBc = new HashMap<>();
        bc.getLignes().forEach(l -> lignesBc.put(l.getId(), l));
        Set<Long> vues = new HashSet<>();
        for (FactureForm.Ligne s : form.getLignes()) {
            if (s == null || s.getBcLigneId() == null || s.getQuantiteFacturee() == null || s.getQuantiteFacturee().signum() == 0) continue;
            BcLigne bcl = lignesBc.get(s.getBcLigneId());
            if (bcl == null || !vues.add(bcl.getId())) throw new IllegalArgumentException("Ligne de facture invalide.");
            if (s.getQuantiteFacturee().signum() < 0 || s.getPrixUnitaire() == null || s.getPrixUnitaire().signum() < 0
                    || s.getTauxTva() == null || s.getTauxTva().signum() < 0)
                throw new IllegalArgumentException("Quantité, prix et TVA facturés doivent être positifs.");
            FactureLigne fl = new FactureLigne();
            fl.setFacture(f);
            fl.setBcLigne(bcl);
            fl.setQuantiteFacturee(s.getQuantiteFacturee());
            fl.setPrixUnitaire(s.getPrixUnitaire());
            fl.setTauxTva(s.getTauxTva());
            f.getLignes().add(fl);
        }
        if (f.getLignes().isEmpty()) throw new IllegalArgumentException("Saisissez au moins une ligne facturée.");
        f = factures.saveAndFlush(f);
        f.setNumeroInterne(NumeroAchat.numero("FAC", f.getId()));
        factures.save(f);
        journal.historiser(ENTITE, f.getId(), "ENREGISTREMENT", financeId, "Facture " + f.getNumeroFacture() + " de " + f.getFournisseur().getEmail()
                + " — " + f.getMontantTtc().toPlainString() + " Ar TTC");
        controler(f.getId(), financeId);
        return f;
    }

    /** Rapprochement BC + réceptions conformes + facture + avoirs : CONFORME ou BLOQUEE (motif détaillé). */
    @Transactional
    public void controler(Long id, Integer financeId) {
        FactureFournisseur f = facture(id);
        if (f.estStatut("ANNULEE") || f.estStatut("EXCEPTION")) throw new IllegalStateException("Cette facture n'est plus contrôlable.");
        ResultatRapprochement r = rapprochement(f);
        String avant = f.getStatutControle().getCode();
        f.setStatutControle(refs.ref(StatutControleFacture.class, r.isConforme() ? "CONFORME" : "BLOQUEE"));
        f.setMotifBlocage(r.getMotifBlocage());
        factures.save(f);
        journal.historiser(ENTITE, id, "CONTROLE_" + f.getStatutControle().getCode(), financeId, r.isConforme() ? "Rapprochement à trois pièces conforme" : r.getMotifBlocage());
        if (!r.isConforme() && !"BLOQUEE".equals(avant))
            journal.notifierFournisseur(f.getFournisseur().getId(), "Facture " + f.getNumeroFacture() + " en attente de régularisation",
                    r.getMotifBlocage(), "/achat/fournisseur/factures");
    }

    /** Exception motivée : la Finance accepte de payer malgré l'écart (règles internes). */
    @Transactional
    public void exception(Long id, String motif, Integer financeId) {
        FactureFournisseur f = facture(id);
        if (!f.estStatut("BLOQUEE")) throw new IllegalStateException("Seule une facture bloquée peut passer en exception.");
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("La justification de l'exception est obligatoire.");
        f.setStatutControle(refs.ref(StatutControleFacture.class, "EXCEPTION"));
        f.setMotifBlocage((f.getMotifBlocage() == null ? "" : f.getMotifBlocage() + " | ") + "Exception : " + motif.trim());
        factures.save(f);
        journal.historiser(ENTITE, id, "EXCEPTION", financeId, motif.trim());
    }

    @Transactional
    public void annuler(Long id, String motif, Integer financeId) {
        FactureFournisseur f = facture(id);
        if (f.estStatut("ANNULEE")) throw new IllegalStateException("Facture déjà annulée.");
        if (situation(f).getPaye().signum() > 0) throw new IllegalStateException("Une facture déjà (partiellement) payée ne peut pas être annulée.");
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif d'annulation est obligatoire.");
        f.setStatutControle(refs.ref(StatutControleFacture.class, "ANNULEE"));
        f.setMotifBlocage(motif.trim());
        factures.save(f);
        journal.historiser(ENTITE, id, "ANNULATION", financeId, motif.trim());
    }

    /** Avoir fournisseur : déduit du montant dû ; s'il solde une réclamation, celle-ci est résolue. */
    @Transactional
    public void enregistrerAvoir(Long factureId, AvoirForm form, String pdf, Integer financeId) {
        FactureFournisseur f = facture(factureId);
        if (f.estStatut("ANNULEE")) throw new IllegalStateException("Facture annulée.");
        if (form.getNumeroAvoir() == null || form.getNumeroAvoir().isBlank()) throw new IllegalArgumentException("Le numéro de l'avoir est obligatoire.");
        if (form.getMontantHt() == null || form.getMontantHt().signum() <= 0) throw new IllegalArgumentException("Le montant HT de l'avoir doit être positif.");
        if (form.getTauxTva() == null || form.getTauxTva().signum() < 0) throw new IllegalArgumentException("Le taux de TVA est obligatoire.");
        if (form.getDateAvoir() == null || form.getDateAvoir().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La date de l'avoir est obligatoire et ne peut pas être future.");
        if (pdf == null) throw new IllegalArgumentException("Le PDF original de l'avoir est obligatoire.");
        Integer existe = jdbc.queryForObject("SELECT count(*) FROM avoir_fournisseur WHERE id_fournisseur = ? AND lower(numero_avoir) = lower(?)",
                Integer.class, f.getFournisseur().getId(), form.getNumeroAvoir().trim());
        if (existe != null && existe > 0) throw new IllegalArgumentException("Cet avoir est déjà enregistré.");
        Reclamation rec = null;
        if (form.getReclamationId() != null) {
            rec = reclamations.findById(form.getReclamationId()).orElseThrow(() -> new IllegalArgumentException("Réclamation introuvable."));
            if (!rec.getFournisseur().getId().equals(f.getFournisseur().getId())) throw new IllegalArgumentException("La réclamation concerne un autre fournisseur.");
        }
        BigDecimal ht = form.getMontantHt().setScale(2, RoundingMode.HALF_UP);
        BigDecimal ttc = ht.add(ht.multiply(form.getTauxTva()).divide(CENT, 2, RoundingMode.HALF_UP));
        SituationFacture s = situation(f);
        if (ttc.compareTo(s.getReste()) > 0) throw new IllegalArgumentException("L'avoir TTC (" + ttc.toPlainString() + ") dépasse le reste dû (" + s.getReste().toPlainString() + ").");
        jdbc.update("""
            INSERT INTO avoir_fournisseur (numero_avoir, id_fournisseur, id_facture, id_reclamation, date_avoir, montant_ht, taux_tva, fichier_pdf, motif)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""", form.getNumeroAvoir().trim(), f.getFournisseur().getId(), factureId,
                rec == null ? null : rec.getId(), form.getDateAvoir(), ht, form.getTauxTva(), pdf,
                form.getMotif() == null || form.getMotif().isBlank() ? null : form.getMotif().trim());
        journal.historiser(ENTITE, factureId, "AVOIR", financeId, "Avoir " + form.getNumeroAvoir().trim() + " : " + ttc.toPlainString() + " Ar TTC"
                + (rec == null ? "" : " (réclamation " + rec.getNumero() + ")"));
        if (rec != null) reclamationService.resoudreParAvoir(rec.getId(), form.getNumeroAvoir().trim(), financeId);
        if (f.estStatut("BLOQUEE") || f.estStatut("A_CONTROLER")) controler(factureId, financeId);
    }

    private Responsable responsable(Integer id) {
        return responsables.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }

    private static String fmt(BigDecimal v) { return v.stripTrailingZeros().toPlainString(); }
}
