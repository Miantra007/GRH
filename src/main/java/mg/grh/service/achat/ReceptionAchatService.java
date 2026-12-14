package mg.grh.service.achat;

import mg.grh.dto.achat.LigneReception;
import mg.grh.dto.achat.ReceptionForm;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.model.achat.ref.*;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Étapes 8, 9 et 10 : livraison, bon de réception, surplus et reste à livrer (RLA).
 *  - le Magasinier saisit le BL (document fournisseur) et crée le BR interne, puis le valide ;
 *  - quantité reçue = acceptée + refusée + quarantaine ; seule l'acceptée entre en stock disponible ;
 *  - une quantité au-delà du RLA doit être mise en quarantaine : c'est un surplus soumis au Directeur Achat ;
 *  - le RLA est recalculé à chaque BR validé ; un complément de livraison = nouveau BR sur le même BC.
 * Un BR validé n'est jamais modifié ni supprimé (une réclamation ultérieure ne change pas l'historique).
 */
@Service
public class ReceptionAchatService {

    public static final String ENTITE = "BON_RECEPTION";

    private final BonCommandeRepository bonsCommande;
    private final BonLivraisonRepository livraisons;
    private final BonReceptionRepository receptions;
    private final SurplusReceptionRepository surplus;
    private final ReclamationRepository reclamations;
    private final ResponsableRepository responsables;
    private final QuantitesAchatService quantites;
    private final StockAchatService stock;
    private final RetourAchatService retours;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;
    private final JdbcTemplate jdbc;

    public ReceptionAchatService(BonCommandeRepository bonsCommande, BonLivraisonRepository livraisons, BonReceptionRepository receptions,
            SurplusReceptionRepository surplus, ReclamationRepository reclamations, ResponsableRepository responsables,
            QuantitesAchatService quantites, StockAchatService stock, RetourAchatService retours, ReferenceAchatService refs,
            JournalAchatService journal, JdbcTemplate jdbc) {
        this.bonsCommande = bonsCommande; this.livraisons = livraisons; this.receptions = receptions; this.surplus = surplus;
        this.reclamations = reclamations; this.responsables = responsables; this.quantites = quantites; this.stock = stock;
        this.retours = retours; this.refs = refs; this.journal = journal; this.jdbc = jdbc;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public BonReception reception(Long id) {
        return receptions.findById(id).orElseThrow(() -> new ResourceNotFoundException("Bon de réception introuvable."));
    }

    @Transactional(readOnly = true)
    public List<BonReception> receptions() { return receptions.findAllByOrderByIdDesc(); }

    @Transactional(readOnly = true)
    public List<BonReception> receptionsDe(Long bcId) { return receptions.findByBonCommandeIdOrderByIdAsc(bcId); }

    @Transactional(readOnly = true)
    public List<BonCommande> commandesAReceptionner() {
        return bonsCommande.findByStatutCodeInOrderByIdDesc(List.of("CONFIRME", "PARTIELLEMENT_LIVRE"));
    }

    @Transactional(readOnly = true)
    public BonCommande commande(Long id) {
        return bonsCommande.findById(id).orElseThrow(() -> new ResourceNotFoundException("Bon de commande introuvable."));
    }

    @Transactional(readOnly = true)
    public List<LigneReception> etatLignes(BonCommande bc) {
        return bc.getLignes().stream().map(l -> new LigneReception(l, l.getQuantite(), quantites.recueValidee(l.getId()),
                quantites.accepteeValidee(l.getId()), quantites.surplusAccepte(l.getId()), quantites.surplusEnAttente(l.getId()),
                quantites.reclamee(l.getId()), quantites.conforme(l), quantites.annulee(l.getId()), quantites.rla(l))).toList();
    }

    @Transactional(readOnly = true)
    public BigDecimal rlaTotal(BonCommande bc) {
        return bc.getLignes().stream().map(quantites::rla).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Réclamations de ce BC dont le fournisseur doit livrer un remplacement. */
    @Transactional(readOnly = true)
    public List<Reclamation> remplacementsAttendus(Long bcId) {
        return reclamations.findByBcLigneBonCommandeIdAndStatutCode(bcId, "REMPLACEMENT_EN_ATTENTE");
    }

    @Transactional(readOnly = true)
    public List<SurplusReception> surplusDe(Long brId) { return surplus.findByBrLigneBonReceptionId(brId); }

    @Transactional(readOnly = true)
    public List<SurplusReception> surplusEnAttente() { return surplus.findByStatutCodeOrderByDateDemandeAsc("EN_ATTENTE"); }

    @Transactional(readOnly = true)
    public List<SurplusReception> tousLesSurplus() { return surplus.findAllByOrderByIdDesc(); }

    /** Réclamation de remplacement rattachée au BR (lien tracé dans historique_achat). */
    @Transactional(readOnly = true)
    public Optional<Reclamation> reclamationRemplacee(Long brId) {
        List<String> c = jdbc.queryForList("SELECT commentaire FROM historique_achat WHERE entite = ? AND id_entite = ? AND action = 'REMPLACEMENT' "
                + "ORDER BY id_historique DESC LIMIT 1", String.class, ENTITE, brId);
        if (c.isEmpty() || c.get(0) == null || !c.get(0).startsWith("#")) return Optional.empty();
        try {
            return reclamations.findById(Long.valueOf(c.get(0).substring(1, c.get(0).indexOf(' '))));
        } catch (RuntimeException e) {
            return Optional.empty();
        }
    }

    // ------------------------------------------------------------------ étape 8 : BL + BR

    @Transactional
    public BonReception enregistrer(Long bcId, ReceptionForm form, String fichierBl, Integer magasinierId) {
        BonCommande bc = commande(bcId);
        if (!bc.estReceptionnable()) throw new IllegalStateException("Le BC doit être confirmé par le fournisseur avant toute réception.");
        if (form.getNumeroBl() == null || form.getNumeroBl().isBlank()) throw new IllegalArgumentException("Le numéro du BL fournisseur est obligatoire.");
        if (form.getDateLivraison() == null || form.getDateLivraison().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La date de livraison est obligatoire et ne peut pas être future.");
        if (livraisons.existsByBonCommandeIdAndNumeroBlFournisseurIgnoreCase(bcId, form.getNumeroBl().trim()))
            throw new IllegalArgumentException("Ce numéro de BL est déjà enregistré pour ce BC.");
        Reclamation remplacement = null;
        if (form.getReclamationId() != null) {
            remplacement = reclamations.findById(form.getReclamationId()).orElseThrow(() -> new IllegalArgumentException("Réclamation introuvable."));
            if (!remplacement.getBcLigne().getBonCommande().getId().equals(bcId) || !remplacement.estStatut("REMPLACEMENT_EN_ATTENTE"))
                throw new IllegalArgumentException("Cette réclamation n'attend pas de remplacement sur ce BC.");
        }
        BonLivraison bl = new BonLivraison();
        bl.setBonCommande(bc);
        bl.setNumeroBlFournisseur(form.getNumeroBl().trim());
        bl.setDateLivraison(form.getDateLivraison());
        bl.setNomLivreur(form.getNomLivreur() == null || form.getNomLivreur().isBlank() ? null : form.getNomLivreur().trim());
        bl.setFichierBl(fichierBl);
        bl = livraisons.save(bl);

        BonReception br = new BonReception();
        br.setNumero(NumeroAchat.temporaire());
        br.setBonCommande(bc);
        br.setBonLivraison(bl);
        br.setMagasinier(responsable(magasinierId));
        br.setStatut(refs.ref(StatutBr.class, "BROUILLON"));
        Map<Long, BcLigne> lignesBc = new HashMap<>();
        bc.getLignes().forEach(l -> lignesBc.put(l.getId(), l));
        for (ReceptionForm.Ligne s : form.getLignes()) {
            if (s == null || s.getBcLigneId() == null) continue;
            BigDecimal recue = nz(s.getQuantiteRecue()), acc = nz(s.getQuantiteAcceptee()), ref = nz(s.getQuantiteRefusee()), qua = nz(s.getQuantiteQuarantaine());
            if (recue.signum() == 0 && acc.signum() == 0 && ref.signum() == 0 && qua.signum() == 0) continue;
            BcLigne bcl = lignesBc.get(s.getBcLigneId());
            if (bcl == null) throw new IllegalArgumentException("Ligne étrangère à ce bon de commande.");
            if (recue.signum() < 0 || acc.signum() < 0 || ref.signum() < 0 || qua.signum() < 0)
                throw new IllegalArgumentException("Les quantités ne peuvent pas être négatives.");
            if (recue.compareTo(acc.add(ref).add(qua)) != 0)
                throw new IllegalArgumentException(bcl.getArticle().getDesignation() + " : quantité reçue = acceptée + refusée + quarantaine.");
            BrLigne l = new BrLigne();
            l.setBonReception(br);
            l.setBcLigne(bcl);
            l.setQuantiteRecue(recue);
            l.setQuantiteAcceptee(acc);
            l.setQuantiteRefusee(ref);
            l.setQuantiteQuarantaine(qua);
            l.setCommentaire(s.getCommentaire() == null || s.getCommentaire().isBlank() ? null : s.getCommentaire().trim());
            br.getLignes().add(l);
        }
        if (br.getLignes().isEmpty()) throw new IllegalArgumentException("Saisissez au moins une ligne reçue.");
        br = receptions.saveAndFlush(br);
        br.setNumero(NumeroAchat.numero("BR", br.getId()));
        receptions.save(br);
        journal.historiser(BonCommandeService.ENTITE, bcId, "RECEPTION_SAISIE", magasinierId, br.getNumero() + " (BL " + bl.getNumeroBlFournisseur() + ")");
        if (remplacement != null)
            journal.historiser(ENTITE, br.getId(), "REMPLACEMENT", magasinierId, "#" + remplacement.getId() + " " + remplacement.getNumero());
        return br;
    }

    /** Saisie et validation en une seule transaction : si la validation échoue, aucun brouillon ne reste. */
    @Transactional
    public BonReception enregistrerEtValider(Long bcId, ReceptionForm form, String fichierBl, Integer magasinierId) {
        BonReception br = enregistrer(bcId, form, fichierBl, magasinierId);
        valider(br.getId(), magasinierId);
        return br;
    }

    /** Validation du BR : contrôles de quantités, mouvements de stock, surplus, RLA et statut du BC. */
    @Transactional
    public void valider(Long brId, Integer magasinierId) {
        BonReception br = reception(brId);
        if (!br.estStatut("BROUILLON")) throw new IllegalStateException("Ce bon de réception n'est plus en brouillon.");
        BonCommande bc = br.getBonCommande();
        if (!bc.estReceptionnable()) throw new IllegalStateException("Le BC n'est plus réceptionnable.");
        List<String> surplusCrees = new ArrayList<>();
        for (BrLigne l : br.getLignes()) {
            BigDecimal rlaAvant = quantites.rla(l.getBcLigne());
            Article article = l.getArticle();
            if (l.getQuantiteAcceptee().compareTo(rlaAvant) > 0)
                throw new IllegalStateException(article.getDesignation() + " : acceptée (" + StockAchatService.fmt(l.getQuantiteAcceptee())
                        + ") > reste à livrer (" + StockAchatService.fmt(rlaAvant) + "). Placez l'excédent en quarantaine : il sera traité comme surplus.");
            if (l.getQuantiteAcceptee().signum() > 0)
                stock.mouvement(article, "ENTREE_RECEPTION", l.getQuantiteAcceptee(), 1, "DISPONIBLE", magasinierId, "BR_LIGNE", l.getId(),
                        "Réception " + br.getNumero() + " / " + bc.getNumero());
            if (l.getQuantiteQuarantaine().signum() > 0)
                stock.mouvement(article, "MISE_EN_QUARANTAINE", l.getQuantiteQuarantaine(), 1, "QUARANTAINE", magasinierId, "BR_LIGNE", l.getId(),
                        "Quarantaine à la réception " + br.getNumero());
            // Surplus = ce qui dépasse le reste à livrer, parmi les quantités mises en quarantaine.
            BigDecimal excedent = l.getQuantiteAcceptee().add(l.getQuantiteQuarantaine()).subtract(rlaAvant).max(BigDecimal.ZERO);
            BigDecimal qteSurplus = excedent.min(l.getQuantiteQuarantaine());
            if (qteSurplus.signum() > 0) {
                SurplusReception s = new SurplusReception();
                s.setBrLigne(l);
                s.setQuantiteSurplus(qteSurplus);
                s.setStatut(refs.ref(StatutSurplus.class, "EN_ATTENTE"));
                s.setDemandeur(responsable(magasinierId));
                surplus.save(s);
                surplusCrees.add(StockAchatService.fmt(qteSurplus) + " " + article.getDesignation());
            }
        }
        br.setStatut(refs.ref(StatutBr.class, "VALIDE"));
        br.setDateValidation(LocalDateTime.now());
        receptions.saveAndFlush(br);
        journal.historiser(BonCommandeService.ENTITE, bc.getId(), "RECEPTION_VALIDEE", magasinierId, br.getNumero());
        // Une livraison peut régulariser une facture bloquée : la Finance doit relancer le rapprochement.
        for (Map<String, Object> f : jdbc.queryForList("""
                SELECT f.id_facture, f.numero_interne FROM facture_fournisseur f
                JOIN ref_facture_fournisseur_statut_controle s ON s.id_statut_controle = f.id_statut_controle
                WHERE f.id_bc = ? AND s.code = 'BLOQUEE'""", bc.getId()))
            journal.notifierRole("Financier", "Livraison reçue : facture " + f.get("numero_interne") + " à recontrôler",
                    br.getNumero() + " validé sur " + bc.getNumero() + ". Relancez le rapprochement pour débloquer le paiement.",
                    "/achat/factures/" + f.get("id_facture"));
        if (!surplusCrees.isEmpty())
            journal.notifierDirecteurAchat("Surplus à arbitrer : " + bc.getNumero(), "Surplus livré : " + String.join(", ", surplusCrees)
                    + ". Les unités sont en quarantaine.", "/achat/surplus");

        reclamationRemplacee(brId).ifPresent(r -> {
            BigDecimal recuePourLigne = br.getLignes().stream().filter(l -> l.getBcLigne().getId().equals(r.getBcLigne().getId()))
                    .map(BrLigne::getQuantiteAcceptee).reduce(BigDecimal.ZERO, BigDecimal::add);
            if (r.estStatut("REMPLACEMENT_EN_ATTENTE") && recuePourLigne.compareTo(r.getQuantite()) >= 0) {
                r.setStatut(refs.ref(StatutReclamation.class, "RESOLUE"));
                reclamations.save(r);
                journal.historiser(ReclamationAchatService.ENTITE, r.getId(), "REMPLACEMENT_RECU", magasinierId, "Remplacement reçu par " + br.getNumero());
                journal.notifierFournisseur(r.getFournisseur().getId(), "Réclamation " + r.getNumero() + " résolue", "Le remplacement a été réceptionné.", "/achat/fournisseur/reclamations/" + r.getId());
            }
        });
        majStatutBc(bc, magasinierId);
        journal.notifierResponsable(bc.getDemande().getCreateur().getId(), "Livraison reçue pour " + bc.getDemande().getNumero(),
                "Le magasin a réceptionné " + br.getNumero() + ". Les articles vous seront remis par le magasinier.", "/achat/demandes/" + bc.getDemande().getId());
    }

    @Transactional
    public void annuler(Long brId, Integer magasinierId) {
        BonReception br = reception(brId);
        if (!br.estStatut("BROUILLON")) throw new IllegalStateException("Un BR validé est conservé : il ne peut pas être annulé.");
        br.setStatut(refs.ref(StatutBr.class, "ANNULE"));
        receptions.save(br);
        journal.historiser(BonCommandeService.ENTITE, br.getBonCommande().getId(), "RECEPTION_ANNULEE", magasinierId, br.getNumero());
    }

    /** LIVRE quand toutes les lignes sont soldées (RLA = 0), sinon PARTIELLEMENT_LIVRE (dès qu'un BR est validé). */
    @Transactional
    public void majStatutBc(BonCommande bc, Integer acteurId) {
        if (bc.estStatut("ANNULE") || bc.estStatut("BROUILLON") || bc.estStatut("ENVOYE")) return;
        boolean auMoinsUne = receptions.existsByBonCommandeIdAndStatutCode(bc.getId(), "VALIDE");
        if (!auMoinsUne) return;
        String cible = rlaTotal(bc).signum() == 0 ? "LIVRE" : "PARTIELLEMENT_LIVRE";
        if (!bc.estStatut(cible)) {
            bc.setStatut(refs.ref(StatutBc.class, cible));
            bonsCommande.save(bc);
            journal.historiser(BonCommandeService.ENTITE, bc.getId(), "STATUT_" + cible, acteurId, "RLA total : " + StockAchatService.fmt(rlaTotal(bc)));
        }
    }

    // ------------------------------------------------------------------ étape 9 : surplus

    @Transactional
    public void deciderSurplus(Long surplusId, boolean accepter, String motif, Integer directeurAchatId) {
        SurplusReception s = surplus.findById(surplusId).orElseThrow(() -> new ResourceNotFoundException("Surplus introuvable."));
        if (!s.estStatut("EN_ATTENTE")) throw new IllegalStateException("Ce surplus a déjà été traité.");
        if (motif == null || motif.isBlank())
            throw new IllegalArgumentException(accepter ? "Documentez l'accord (prix, avenant éventuel)." : "Le motif du refus est obligatoire.");
        BrLigne l = s.getBrLigne();
        BonCommande bc = l.getBcLigne().getBonCommande();
        s.setStatut(refs.ref(StatutSurplus.class, accepter ? "ACCEPTE" : "REFUSE"));
        s.setDecideur(responsable(directeurAchatId));
        s.setMotif(motif.trim());
        s.setDateDecision(LocalDateTime.now());
        surplus.save(s);
        if (accepter) {
            // Libération : sortie de quarantaine puis entrée en stock disponible.
            stock.transferer(l.getArticle(), "SORTIE_QUARANTAINE", "ENTREE_RECEPTION", s.getQuantiteSurplus(), "QUARANTAINE", "DISPONIBLE",
                    directeurAchatId, "SURPLUS", s.getId(), "Surplus accepté : " + motif.trim());
        } else {
            BonRetour retour = retours.creerDepuisSurplus(s, directeurAchatId);
            journal.notifierRole("Magasinier", "Surplus refusé : retour " + retour.getNumero(),
                    "Préparez le retour des unités en surplus au fournisseur.", "/achat/retours/" + retour.getId());
        }
        journal.historiser(BonCommandeService.ENTITE, bc.getId(), accepter ? "SURPLUS_ACCEPTE" : "SURPLUS_REFUSE", directeurAchatId,
                StockAchatService.fmt(s.getQuantiteSurplus()) + " " + l.getArticle().getDesignation() + " : " + motif.trim());
        journal.notifierFournisseur(bc.getFournisseur().getId(), "Surplus livré sur " + bc.getNumero() + (accepter ? " accepté" : " refusé"),
                motif.trim(), "/achat/fournisseur/commandes/" + bc.getId());
    }

    private Responsable responsable(Integer id) {
        return responsables.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }

    private static BigDecimal nz(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
}
