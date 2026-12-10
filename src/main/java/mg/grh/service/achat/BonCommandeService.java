package mg.grh.service.achat;

import mg.grh.dto.achat.BonCommandeForm;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.model.achat.ref.DecisionConfirmationBc;
import mg.grh.model.achat.ref.StatutBc;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Étape 7 : bon de commande émis par l'entreprise à partir du devis retenu par la DG.
 * BROUILLON -> ENVOYE -> CONFIRME (fournisseur) -> PARTIELLEMENT_LIVRE / LIVRE (réceptions) ; ANNULE.
 * Une modification après émission est un avenant : elle est historisée (avant / après, motif),
 * jamais écrasée silencieusement. Plusieurs BC peuvent exister pour une même DA.
 */
@Service
public class BonCommandeService {

    public static final String ENTITE = "BON_COMMANDE";

    private final BonCommandeRepository bonsCommande;
    private final ConfirmationCommandeRepository confirmations;
    private final BonReceptionRepository receptions;
    private final ResponsableRepository responsables;
    private final ConsultationAchatService consultations;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;

    public BonCommandeService(BonCommandeRepository bonsCommande, ConfirmationCommandeRepository confirmations,
            BonReceptionRepository receptions, ResponsableRepository responsables, ConsultationAchatService consultations,
            ReferenceAchatService refs, JournalAchatService journal) {
        this.bonsCommande = bonsCommande; this.confirmations = confirmations; this.receptions = receptions;
        this.responsables = responsables; this.consultations = consultations; this.refs = refs; this.journal = journal;
    }

    @Transactional(readOnly = true)
    public BonCommande commande(Long id) {
        return bonsCommande.findById(id).orElseThrow(() -> new ResourceNotFoundException("Bon de commande introuvable."));
    }

    @Transactional(readOnly = true)
    public List<BonCommande> commandes() { return bonsCommande.findAllByOrderByIdDesc(); }

    @Transactional(readOnly = true)
    public List<BonCommande> commandesDe(Long daId) { return bonsCommande.findByDemandeIdOrderByIdAsc(daId); }

    /** Le fournisseur ne voit que ses BC déjà émis (jamais les brouillons internes). */
    @Transactional(readOnly = true)
    public List<BonCommande> commandesDuFournisseur(Integer fournisseurId) {
        return bonsCommande.findByFournisseurIdAndStatutCodeNotOrderByIdDesc(fournisseurId, "BROUILLON").stream()
                .filter(bc -> bc.getDateEnvoi() != null).toList();
    }

    @Transactional(readOnly = true)
    public BonCommande commandeDuFournisseur(Long bcId, Integer fournisseurId) {
        BonCommande bc = commande(bcId);
        if (!bc.getFournisseur().getId().equals(fournisseurId) || bc.getDateEnvoi() == null)
            throw new SecurityException("Ce bon de commande ne vous est pas adressé.");
        return bc;
    }

    @Transactional(readOnly = true)
    public List<ConfirmationCommande> confirmations(Long bcId) { return confirmations.findByBonCommandeIdOrderByDateReponseAsc(bcId); }

    /** Consultations terminées dont le devis retenu n'a pas encore de BC actif. */
    @Transactional(readOnly = true)
    public List<Consultation> consultationsSansBc() {
        return consultations.consultations().stream().filter(c -> c.estStatut("TERMINEE"))
                .filter(c -> consultations.devisRetenu(c).map(d -> !bonsCommande.existsByDevisIdAndStatutCodeNot(d.getId(), "ANNULE")).orElse(false))
                .toList();
    }

    @Transactional
    public BonCommande creer(Long consultationId, Integer createurId) {
        Consultation c = consultations.consultation(consultationId);
        if (!c.estStatut("TERMINEE")) throw new IllegalStateException("La DG n'a pas encore retenu de fournisseur pour cette consultation.");
        DevisFournisseur devis = consultations.devisRetenu(c).orElseThrow(() -> new IllegalStateException("Aucun devis retenu."));
        if (bonsCommande.existsByDevisIdAndStatutCodeNot(devis.getId(), "ANNULE")) throw new IllegalStateException("Un BC existe déjà pour ce devis.");
        BonCommande bc = new BonCommande();
        bc.setNumero(NumeroAchat.temporaire());
        bc.setDemande(c.getDemande());
        bc.setFournisseur(devis.getFournisseur());
        bc.setDevis(devis);
        bc.setCreateur(responsable(createurId));
        bc.setDelaiLivraisonJours(devis.getDelaiLivraisonJours());
        bc.setDelaiPaiementJours(devis.getDelaiPaiementJours());
        bc.setConditions(devis.getConditions());
        bc.setStatut(refs.ref(StatutBc.class, "BROUILLON"));
        for (DevisLigne dl : devis.getLignes()) {
            BigDecimal qte = dl.getQuantite().min(consultations.resteACommander(dl.getDaLigne()));
            if (qte.signum() <= 0) continue;
            BcLigne l = new BcLigne();
            l.setBonCommande(bc);
            l.setDaLigne(dl.getDaLigne());
            l.setQuantite(qte);
            l.setPrixUnitaire(dl.getPrixUnitaire());
            l.setTauxTva(dl.getTauxTva());
            bc.getLignes().add(l);
        }
        if (bc.getLignes().isEmpty()) throw new IllegalStateException("Plus aucune quantité à commander pour ce devis.");
        bc = bonsCommande.saveAndFlush(bc);
        bc.setNumero(NumeroAchat.numero("BC", bc.getId()));
        bonsCommande.save(bc);
        journal.historiser(ENTITE, bc.getId(), "CREATION", createurId, "BC préparé depuis le devis retenu de " + devis.getFournisseur().getEmail()
                + " (consultation " + c.getNumero() + ")");
        return bc;
    }

    @Transactional
    public void modifier(Long bcId, BonCommandeForm form, Integer userId) {
        BonCommande bc = commande(bcId);
        if (!bc.estStatut("BROUILLON")) throw new IllegalStateException("Seul un BC en brouillon peut être modifié.");
        boolean avenant = bc.getDateEnvoi() != null;
        if (avenant && (form.getMotifAvenant() == null || form.getMotifAvenant().isBlank()))
            throw new IllegalArgumentException("Ce BC a déjà été envoyé : le motif de l'avenant est obligatoire.");
        if (form.getDelaiLivraisonJours() != null && form.getDelaiLivraisonJours() < 0
                || form.getDelaiPaiementJours() != null && form.getDelaiPaiementJours() < 0)
            throw new IllegalArgumentException("Les délais doivent être positifs.");
        List<String> changements = new ArrayList<>();
        if (!Objects.equals(bc.getDelaiLivraisonJours(), form.getDelaiLivraisonJours()))
            changements.add("délai livraison " + bc.getDelaiLivraisonJours() + " → " + form.getDelaiLivraisonJours() + " j");
        if (!Objects.equals(bc.getDelaiPaiementJours(), form.getDelaiPaiementJours()))
            changements.add("délai paiement " + bc.getDelaiPaiementJours() + " → " + form.getDelaiPaiementJours() + " j");
        String conditions = form.getConditions() == null || form.getConditions().isBlank() ? null : form.getConditions().trim();
        if (!Objects.equals(bc.getConditions(), conditions)) changements.add("conditions modifiées");
        bc.setDelaiLivraisonJours(form.getDelaiLivraisonJours());
        bc.setDelaiPaiementJours(form.getDelaiPaiementJours());
        bc.setConditions(conditions);
        Map<Long, BonCommandeForm.Ligne> saisies = new HashMap<>();
        form.getLignes().forEach(l -> { if (l.getBcLigneId() != null) saisies.put(l.getBcLigneId(), l); });
        for (BcLigne l : bc.getLignes()) {
            BonCommandeForm.Ligne s = saisies.get(l.getId());
            if (s == null) continue;
            if (s.getQuantite() == null || s.getQuantite().signum() <= 0 || s.getPrixUnitaire() == null || s.getPrixUnitaire().signum() < 0
                    || s.getTauxTva() == null || s.getTauxTva().signum() < 0)
                throw new IllegalArgumentException("Quantités strictement positives, prix et TVA positifs obligatoires.");
            BigDecimal max = consultations.resteACommander(l.getDaLigne()).add(l.getQuantite());
            if (s.getQuantite().compareTo(max) > 0)
                throw new IllegalArgumentException(l.getArticle().getDesignation() + " : quantité maximale " + StockAchatService.fmt(max) + " (quantité à acheter de la DA).");
            if (s.getQuantite().compareTo(l.getQuantite()) != 0)
                changements.add(l.getArticle().getDesignation() + " qté " + StockAchatService.fmt(l.getQuantite()) + " → " + StockAchatService.fmt(s.getQuantite()));
            if (s.getPrixUnitaire().compareTo(l.getPrixUnitaire()) != 0)
                changements.add(l.getArticle().getDesignation() + " PU " + l.getPrixUnitaire().toPlainString() + " → " + s.getPrixUnitaire().toPlainString());
            if (s.getTauxTva().compareTo(l.getTauxTva()) != 0)
                changements.add(l.getArticle().getDesignation() + " TVA " + l.getTauxTva().toPlainString() + " → " + s.getTauxTva().toPlainString() + " %");
            l.setQuantite(s.getQuantite());
            l.setPrixUnitaire(s.getPrixUnitaire());
            l.setTauxTva(s.getTauxTva());
        }
        bonsCommande.save(bc);
        if (!changements.isEmpty() || avenant)
            journal.historiser(ENTITE, bcId, avenant ? "AVENANT" : "MODIFICATION", userId,
                    String.join(" ; ", changements) + (avenant ? ". Motif : " + form.getMotifAvenant().trim() : ""));
    }

    @Transactional
    public void envoyer(Long bcId, Integer userId) {
        BonCommande bc = commande(bcId);
        if (!bc.estStatut("BROUILLON")) throw new IllegalStateException("Seul un BC en brouillon peut être envoyé.");
        if (bc.getLignes().isEmpty()) throw new IllegalStateException("Le BC n'a aucune ligne.");
        boolean renvoi = bc.getDateEnvoi() != null;
        bc.setStatut(refs.ref(StatutBc.class, "ENVOYE"));
        bc.setDateEnvoi(LocalDateTime.now());
        bonsCommande.save(bc);
        journal.historiser(ENTITE, bcId, renvoi ? "ENVOI_AVENANT" : "ENVOI", userId, "BC envoyé à " + bc.getFournisseur().getEmail()
                + " — total TTC " + bc.getMontantTtc().toPlainString() + " Ar");
        journal.notifierFournisseur(bc.getFournisseur().getId(), (renvoi ? "Avenant au bon de commande " : "Nouveau bon de commande ") + bc.getNumero(),
                "Merci de confirmer, refuser ou demander une modification de la commande.", "/achat/fournisseur/commandes/" + bcId);
    }

    @Transactional
    public void annuler(Long bcId, String motif, Integer userId) {
        BonCommande bc = commande(bcId);
        if (bc.estStatut("ANNULE") || bc.estStatut("LIVRE") || bc.estStatut("PARTIELLEMENT_LIVRE"))
            throw new IllegalStateException("Ce BC ne peut plus être annulé.");
        if (receptions.existsByBonCommandeIdAndStatutCode(bcId, "VALIDE")) throw new IllegalStateException("Des réceptions ont déjà été validées.");
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif d'annulation est obligatoire.");
        bc.setStatut(refs.ref(StatutBc.class, "ANNULE"));
        bonsCommande.save(bc);
        journal.historiser(ENTITE, bcId, "ANNULATION", userId, motif.trim());
        if (bc.getDateEnvoi() != null) journal.notifierFournisseur(bc.getFournisseur().getId(), "Bon de commande " + bc.getNumero() + " annulé",
                motif.trim(), "/achat/fournisseur/commandes/" + bcId);
    }

    /** Réponse du fournisseur connecté : confirmer, refuser (motif) ou demander une modification (motif). */
    @Transactional
    public void repondre(Long bcId, Integer fournisseurId, String decision, String commentaire) {
        BonCommande bc = commandeDuFournisseur(bcId, fournisseurId);
        if (!bc.estStatut("ENVOYE")) throw new IllegalStateException("Ce bon de commande n'attend pas de réponse.");
        String c = commentaire == null || commentaire.isBlank() ? null : commentaire.trim();
        if (!"CONFIRMEE".equals(decision) && c == null) throw new IllegalArgumentException("Le motif est obligatoire.");
        ConfirmationCommande rep = new ConfirmationCommande();
        rep.setBonCommande(bc);
        rep.setResponsable(bc.getFournisseur());
        rep.setDecision(refs.ref(DecisionConfirmationBc.class, decision));
        rep.setCommentaire(c);
        confirmations.save(rep);
        switch (decision) {
            case "CONFIRMEE" -> { bc.setStatut(refs.ref(StatutBc.class, "CONFIRME")); bc.setDateConfirmation(LocalDateTime.now()); }
            case "REFUSEE" -> bc.setStatut(refs.ref(StatutBc.class, "ANNULE"));
            case "MODIFICATION_DEMANDEE" -> bc.setStatut(refs.ref(StatutBc.class, "BROUILLON"));
            default -> throw new IllegalArgumentException("Réponse inconnue.");
        }
        bonsCommande.save(bc);
        journal.historiser(ENTITE, bcId, "REPONSE_" + decision, fournisseurId, c);
        journal.notifierDirecteurAchat("BC " + bc.getNumero() + " : " + rep.getDecision().getLibelle(),
                c == null ? "Le fournisseur a confirmé la commande. La livraison peut être attendue." : c, "/achat/commandes/" + bcId);
        if ("CONFIRMEE".equals(decision)) journal.notifierRole("Magasinier", "Livraison attendue : " + bc.getNumero(),
                "Le fournisseur a confirmé la commande.", "/achat/receptions/commande/" + bcId);
    }

    private Responsable responsable(Integer id) {
        return responsables.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }
}
