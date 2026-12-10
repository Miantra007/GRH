package mg.grh.service.achat;

import mg.grh.dto.achat.RetourForm;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.model.achat.ref.MotifRetour;
import mg.grh.model.achat.ref.StatutRetour;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.BonRetourRepository;
import mg.grh.repository.achat.BrLigneRepository;
import mg.grh.repository.achat.ReclamationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Étape 12 : bon de retour fournisseur.
 *  BROUILLON (préparé) -> VALIDE (autorisé par le Directeur Achat) -> REMIS_FOURNISSEUR (sortie physique par le Magasinier).
 * La sortie de stock se fait d'abord sur la quarantaine (articles isolés, jamais rendus disponibles) puis,
 * seulement pour le reste, sur le stock disponible : pas de double sortie.
 * Le retour physique est distinct de la résolution commerciale (remplacement, avoir, remboursement...).
 */
@Service
public class RetourAchatService {

    public static final String ENTITE = "BON_RETOUR";

    private final BonRetourRepository retours;
    private final BrLigneRepository brLignes;
    private final ReclamationRepository reclamations;
    private final ResponsableRepository responsables;
    private final QuantitesAchatService quantites;
    private final StockAchatService stock;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;

    public RetourAchatService(BonRetourRepository retours, BrLigneRepository brLignes, ReclamationRepository reclamations,
            ResponsableRepository responsables, QuantitesAchatService quantites, StockAchatService stock,
            ReferenceAchatService refs, JournalAchatService journal) {
        this.retours = retours; this.brLignes = brLignes; this.reclamations = reclamations; this.responsables = responsables;
        this.quantites = quantites; this.stock = stock; this.refs = refs; this.journal = journal;
    }

    @Transactional(readOnly = true)
    public BonRetour retour(Long id) { return retours.findById(id).orElseThrow(() -> new ResourceNotFoundException("Bon de retour introuvable.")); }

    @Transactional(readOnly = true)
    public List<BonRetour> retours() { return retours.findAllByOrderByIdDesc(); }

    /** Motif de retour proposé selon le type de réclamation. */
    public static String motifPourReclamation(Reclamation r) {
        return switch (r.getType().getCode()) {
            case "DETERIORATION" -> "DETERIORATION";
            case "MAUVAISE_QUALITE", "DEFAUT_FONCTIONNEMENT" -> "MAUVAISE_QUALITE";
            case "NON_CONFORMITE" -> "MAUVAIS_PRODUIT";
            case "QUANTITE_MANQUANTE" -> "QUANTITE";
            default -> "AUTRE";
        };
    }

    @Transactional
    public BonRetour creer(RetourForm form, Integer createurId) {
        BrLigne brl;
        Reclamation rec = null;
        BigDecimal max;
        if (form.getReclamationId() != null) {
            rec = reclamations.findById(form.getReclamationId()).orElseThrow(() -> new IllegalArgumentException("Réclamation introuvable."));
            if (rec.estStatut("BROUILLON") || rec.estStatut("ANNULEE")) throw new IllegalStateException("La réclamation doit d'abord être envoyée au fournisseur.");
            brl = rec.getBrLigne();
            max = rec.getQuantite();
        } else {
            brl = brLignes.findById(form.getBrLigneId() == null ? -1L : form.getBrLigneId())
                    .orElseThrow(() -> new IllegalArgumentException("Choisissez une ligne de réception."));
            // Hors réclamation, seules les unités mises en quarantaine à la réception peuvent être retournées.
            max = brl.getQuantiteQuarantaine();
        }
        if (form.getQuantite() == null || form.getQuantite().signum() <= 0) throw new IllegalArgumentException("La quantité retournée doit être positive.");
        if (form.getQuantite().compareTo(max) > 0)
            throw new IllegalArgumentException("Quantité maximale retournable : " + StockAchatService.fmt(max)
                    + (rec == null ? " (unités en quarantaine ; un défaut sur des unités acceptées passe par une réclamation)." : "."));
        MotifRetour motif = refs.parId(MotifRetour.class, form.getMotifId());
        return creer(brl, rec, form.getQuantite(), motif, form.getCommentaire(), createurId);
    }

    @Transactional
    public BonRetour creerDepuisSurplus(SurplusReception s, Integer createurId) {
        return creer(s.getBrLigne(), null, s.getQuantiteSurplus(), refs.ref(MotifRetour.class, "SURPLUS_REFUSE"),
                "Surplus refusé : " + s.getMotif(), createurId);
    }

    private BonRetour creer(BrLigne brl, Reclamation rec, BigDecimal quantite, MotifRetour motif, String commentaire, Integer createurId) {
        BonCommande bc = brl.getBcLigne().getBonCommande();
        BonRetour r = new BonRetour();
        r.setNumero(NumeroAchat.temporaire());
        r.setBonCommande(bc);
        r.setFournisseur(bc.getFournisseur());
        r.setReclamation(rec);
        r.setCreateur(responsable(createurId));
        r.setStatut(refs.ref(StatutRetour.class, "BROUILLON"));
        r.setCommentaire(commentaire == null || commentaire.isBlank() ? null : commentaire.trim());
        BonRetourLigne l = new BonRetourLigne();
        l.setBonRetour(r);
        l.setBrLigne(brl);
        l.setArticle(brl.getArticle());
        l.setQuantite(quantite);
        l.setMotif(motif);
        r.getLignes().add(l);
        r = retours.saveAndFlush(r);
        r.setNumero(NumeroAchat.numero("RET", r.getId()));
        retours.save(r);
        journal.historiser(ENTITE, r.getId(), "CREATION", createurId, StockAchatService.fmt(quantite) + " " + brl.getArticle().getDesignation()
                + " — motif " + motif.getCode() + (rec == null ? "" : " — réclamation " + rec.getNumero()));
        journal.notifierDirecteurAchat("Bon de retour à autoriser : " + r.getNumero(), "Retour de " + StockAchatService.fmt(quantite) + " "
                + brl.getArticle().getDesignation() + " à " + bc.getFournisseur().getEmail(), "/achat/retours/" + r.getId());
        return r;
    }

    @Transactional
    public void valider(Long id, Integer directeurAchatId) {
        BonRetour r = retour(id);
        if (!r.estStatut("BROUILLON")) throw new IllegalStateException("Ce retour n'est plus en brouillon.");
        r.setStatut(refs.ref(StatutRetour.class, "VALIDE"));
        retours.save(r);
        journal.historiser(ENTITE, id, "AUTORISATION", directeurAchatId, "Retour autorisé par le Directeur Achat");
        journal.notifierRole("Magasinier", "Retour autorisé : " + r.getNumero(), "Préparez la sortie physique vers le fournisseur.", "/achat/retours/" + id);
        journal.notifierFournisseur(r.getFournisseur().getId(), "Retour de marchandises " + r.getNumero(),
                "Des articles de la commande " + r.getBonCommande().getNumero() + " vont vous être retournés.", "/achat/fournisseur/commandes/" + r.getBonCommande().getId());
    }

    /** Sortie physique : quarantaine d'abord, stock disponible ensuite. La preuve de remise est notée. */
    @Transactional
    public void remettre(Long id, String preuve, Integer magasinierId) {
        BonRetour r = retour(id);
        if (!r.estStatut("VALIDE")) throw new IllegalStateException("Le retour doit être autorisé par le Directeur Achat avant la sortie physique.");
        if (preuve == null || preuve.isBlank()) throw new IllegalArgumentException("Indiquez la preuve de remise (transporteur, bordereau, personne...).");
        for (BonRetourLigne l : r.getLignes()) {
            Article a = l.getArticle();
            BigDecimal enQuarantaine = quantites.stockQuarantaine(a.getId()).min(l.getQuantite()).max(BigDecimal.ZERO);
            BigDecimal reste = l.getQuantite().subtract(enQuarantaine);
            if (reste.signum() > 0 && quantites.stockDisponible(a.getId()).compareTo(reste) < 0)
                throw new IllegalStateException(a.getDesignation() + " : stock insuffisant pour le retour.");
            if (enQuarantaine.signum() > 0)
                stock.mouvement(a, "SORTIE_RETOUR", enQuarantaine, -1, "QUARANTAINE", magasinierId, ENTITE, r.getId(), "Retour " + r.getNumero());
            if (reste.signum() > 0)
                stock.mouvement(a, "SORTIE_RETOUR", reste, -1, "DISPONIBLE", magasinierId, ENTITE, r.getId(), "Retour " + r.getNumero());
        }
        r.setStatut(refs.ref(StatutRetour.class, "REMIS_FOURNISSEUR"));
        r.setCommentaire((r.getCommentaire() == null ? "" : r.getCommentaire() + " | ") + "Remise : " + preuve.trim());
        retours.save(r);
        journal.historiser(ENTITE, id, "REMISE_FOURNISSEUR", magasinierId, preuve.trim());
        journal.notifierDirecteurAchat("Retour " + r.getNumero() + " remis au fournisseur", preuve.trim(), "/achat/retours/" + id);
    }

    @Transactional
    public void annuler(Long id, String motif, Integer userId) {
        BonRetour r = retour(id);
        if (!(r.estStatut("BROUILLON") || r.estStatut("VALIDE"))) throw new IllegalStateException("Un retour remis au fournisseur ne peut plus être annulé.");
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif d'annulation est obligatoire.");
        r.setStatut(refs.ref(StatutRetour.class, "ANNULE"));
        retours.save(r);
        journal.historiser(ENTITE, id, "ANNULATION", userId, motif.trim());
    }

    private Responsable responsable(Integer id) {
        return responsables.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }
}
