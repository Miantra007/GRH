package mg.grh.service.achat;

import mg.grh.dto.achat.ReclamationForm;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.model.achat.ref.*;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.BrLigneRepository;
import mg.grh.repository.achat.ReclamationRepository;
import mg.grh.repository.achat.ReponseReclamationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

/**
 * Étape 11 : réclamation après réception (défaut découvert après le départ du livreur).
 * La réception initiale n'est jamais modifiée : la réclamation est liée à la ligne de BC ET à la ligne reçue.
 * Les articles défectueux sont isolés en quarantaine dès la création (ils ne sont plus disponibles).
 *
 * BROUILLON -> ENVOYEE (Directeur Achat) -> EN_ATTENTE_REPONSE (lue par le fournisseur)
 *   -> REMPLACEMENT_EN_ATTENTE (remplacement / réparation) -> RESOLUE (BR de remplacement validé)
 *   -> ACCEPTEE (avoir / remboursement / autre) -> RESOLUE (avoir enregistré ou clôture)
 *   -> REFUSEE (refus motivé du fournisseur) ; ANNULEE (brouillon abandonné).
 */
@Service
public class ReclamationAchatService {

    public static final String ENTITE = "RECLAMATION";

    private final ReclamationRepository reclamations;
    private final ReponseReclamationRepository reponses;
    private final BrLigneRepository brLignes;
    private final ResponsableRepository responsables;
    private final QuantitesAchatService quantites;
    private final StockAchatService stock;
    private final ReceptionAchatService receptions;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;

    public ReclamationAchatService(ReclamationRepository reclamations, ReponseReclamationRepository reponses, BrLigneRepository brLignes,
            ResponsableRepository responsables, QuantitesAchatService quantites, StockAchatService stock, ReceptionAchatService receptions,
            ReferenceAchatService refs, JournalAchatService journal) {
        this.reclamations = reclamations; this.reponses = reponses; this.brLignes = brLignes; this.responsables = responsables;
        this.quantites = quantites; this.stock = stock; this.receptions = receptions; this.refs = refs; this.journal = journal;
    }

    @Transactional(readOnly = true)
    public Reclamation reclamation(Long id) { return reclamations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Réclamation introuvable.")); }

    @Transactional(readOnly = true)
    public List<Reclamation> toutes() { return reclamations.findAllByOrderByIdDesc(); }

    @Transactional(readOnly = true)
    public List<Reclamation> desDepartements(Collection<Integer> departementIds) {
        return departementIds.isEmpty() ? List.of() : reclamations.findByBcLigneDaLigneDemandeDepartementIdInOrderByIdDesc(departementIds);
    }

    /** Le fournisseur ne voit que ses réclamations envoyées (jamais les brouillons internes). */
    @Transactional(readOnly = true)
    public List<Reclamation> duFournisseur(Integer fournisseurId) {
        return reclamations.findByFournisseurIdAndStatutCodeNotOrderByIdDesc(fournisseurId, "BROUILLON").stream()
                .filter(r -> r.getDateEnvoi() != null).toList();
    }

    @Transactional(readOnly = true)
    public BrLigne brLigne(Long id) { return brLignes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Ligne de réception introuvable.")); }

    /** Quantité encore réclamable sur une ligne reçue : acceptée - déjà réclamée (hors annulées). */
    @Transactional(readOnly = true)
    public BigDecimal reclamable(BrLigne l) {
        BigDecimal deja = reclamations.findByBrLigneId(l.getId()).stream().filter(r -> !r.estStatut("ANNULEE"))
                .map(Reclamation::getQuantite).reduce(BigDecimal.ZERO, BigDecimal::add);
        return l.getQuantiteAcceptee().subtract(deja).max(BigDecimal.ZERO);
    }

    @Transactional
    public Reclamation creer(ReclamationForm f, List<String[]> pieces, Integer createurId) {
        BrLigne l = brLigne(f.getBrLigneId());
        if (!l.getBonReception().estStatut("VALIDE")) throw new IllegalStateException("La réclamation porte sur une réception validée.");
        if (f.getQuantite() == null || f.getQuantite().signum() <= 0) throw new IllegalArgumentException("La quantité concernée doit être positive.");
        BigDecimal max = reclamable(l);
        if (f.getQuantite().compareTo(max) > 0) throw new IllegalArgumentException("Quantité maximale réclamable sur cette ligne : " + StockAchatService.fmt(max) + ".");
        if (f.getDescription() == null || f.getDescription().isBlank()) throw new IllegalArgumentException("La description détaillée est obligatoire.");
        if (f.getDateConstatation() == null || f.getDateConstatation().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La date de constatation est obligatoire et ne peut pas être future.");
        BonCommande bc = l.getBcLigne().getBonCommande();
        Reclamation r = new Reclamation();
        r.setNumero(NumeroAchat.temporaire());
        r.setBcLigne(l.getBcLigne());
        r.setBrLigne(l);
        r.setType(refs.parId(TypeReclamation.class, f.getTypeId()));
        r.setSolutionDemandee(refs.parId(SolutionDemandee.class, f.getSolutionId()));
        r.setQuantite(f.getQuantite());
        r.setDescription(f.getDescription().trim());
        r.setDateConstatation(f.getDateConstatation());
        r.setStatut(refs.ref(StatutReclamation.class, "BROUILLON"));
        r.setCreateur(responsable(createurId));
        r.setFournisseur(bc.getFournisseur());
        for (String[] p : pieces) {
            ReclamationPiece piece = new ReclamationPiece();
            piece.setReclamation(r);
            piece.setCheminFichier(p[0]);
            piece.setNomFichier(p[1]);
            piece.setTypeMime(p[2]);
            r.getPieces().add(piece);
        }
        r = reclamations.saveAndFlush(r);
        r.setNumero(NumeroAchat.numero("RCL", r.getId()));
        reclamations.save(r);

        // Isolement des articles défectueux : ils ne doivent plus être disponibles.
        Article a = l.getArticle();
        if ("DEPARTEMENT".equals(f.getLocalisation())) {
            // Déjà remis au département : retour au magasin, directement en quarantaine (diminue le « déjà distribué »).
            stock.mouvement(a, "ENTREE_RETOUR", f.getQuantite(), 1, "QUARANTAINE", createurId, QuantitesAchatService.REF_DA_LIGNE,
                    l.getBcLigne().getDaLigne().getId(), "Retour du département pour la réclamation " + r.getNumero());
        } else {
            stock.transferer(a, "MISE_EN_QUARANTAINE", "MISE_EN_QUARANTAINE", f.getQuantite(), "DISPONIBLE", "QUARANTAINE", createurId,
                    ENTITE, r.getId(), "Défaut constaté : réclamation " + r.getNumero());
        }
        journal.historiser(ENTITE, r.getId(), "CREATION", createurId, StockAchatService.fmt(r.getQuantite()) + " " + a.getDesignation()
                + " — " + r.getType().getCode() + " — articles isolés en quarantaine");
        journal.historiser(BonCommandeService.ENTITE, bc.getId(), "RECLAMATION", createurId, r.getNumero());
        journal.notifierDirecteurAchat("Réclamation à vérifier : " + r.getNumero(), r.getDescription(), "/achat/reclamations/" + r.getId());
        receptions.majStatutBc(bc, createurId);
        return r;
    }

    @Transactional
    public void envoyer(Long id, Integer directeurAchatId) {
        Reclamation r = reclamation(id);
        if (!r.estStatut("BROUILLON")) throw new IllegalStateException("Cette réclamation a déjà été envoyée.");
        r.setStatut(refs.ref(StatutReclamation.class, "ENVOYEE"));
        r.setDateEnvoi(LocalDateTime.now());
        reclamations.save(r);
        journal.historiser(ENTITE, id, "ENVOI", directeurAchatId, "Envoyée à " + r.getFournisseur().getEmail());
        journal.notifierFournisseur(r.getFournisseur().getId(), "Réclamation " + r.getNumero(),
                StockAchatService.fmt(r.getQuantite()) + " " + r.getArticle().getDesignation() + " : " + r.getType().getLibelle()
                        + ". Solution demandée : " + r.getSolutionDemandee().getLibelle(), "/achat/fournisseur/reclamations/" + id);
    }

    @Transactional
    public void annuler(Long id, String motif, Integer userId) {
        Reclamation r = reclamation(id);
        if (!r.estStatut("BROUILLON")) throw new IllegalStateException("Seule une réclamation en brouillon peut être annulée.");
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif d'annulation est obligatoire.");
        r.setStatut(refs.ref(StatutReclamation.class, "ANNULEE"));
        reclamations.save(r);
        // Les articles sont jugés conformes : sortie de quarantaine, retour au stock disponible.
        stock.transferer(r.getArticle(), "SORTIE_QUARANTAINE", "AJUSTEMENT", r.getQuantite(), "QUARANTAINE", "DISPONIBLE", userId,
                ENTITE, id, "Réclamation " + r.getNumero() + " annulée");
        journal.historiser(ENTITE, id, "ANNULATION", userId, motif.trim());
        receptions.majStatutBc(r.getBcLigne().getBonCommande(), userId);
    }

    /** Ouverture par le fournisseur : accusé de lecture (ENVOYEE -> EN_ATTENTE_REPONSE). */
    @Transactional
    public Reclamation ouvrirParFournisseur(Long id, Integer fournisseurId) {
        Reclamation r = reclamation(id);
        if (!r.getFournisseur().getId().equals(fournisseurId) || r.getDateEnvoi() == null)
            throw new SecurityException("Cette réclamation ne vous est pas adressée.");
        if (r.estStatut("ENVOYEE")) {
            r.setStatut(refs.ref(StatutReclamation.class, "EN_ATTENTE_REPONSE"));
            reclamations.save(r);
        }
        return r;
    }

    @Transactional
    public void repondre(Long id, Integer fournisseurId, Long solutionId, String texte) {
        Reclamation r = ouvrirParFournisseur(id, fournisseurId);
        if (!r.estStatut("EN_ATTENTE_REPONSE")) throw new IllegalStateException("Cette réclamation n'attend pas de réponse.");
        if (texte == null || texte.isBlank()) throw new IllegalArgumentException("La réponse est obligatoire.");
        SolutionProposee solution = refs.parId(SolutionProposee.class, solutionId);
        ReponseReclamation rep = new ReponseReclamation();
        rep.setReclamation(r);
        rep.setResponsable(r.getFournisseur());
        rep.setReponseFournisseur(texte.trim());
        rep.setSolutionProposee(solution);
        rep.setStatutDecision(refs.ref(StatutDecisionReponse.class, "PROPOSEE"));
        reponses.save(rep);
        r.getReponses().add(rep);
        String statut = switch (solution.getCode()) {
            case "REMPLACEMENT", "REPARATION" -> "REMPLACEMENT_EN_ATTENTE";
            case "REFUS" -> "REFUSEE";
            default -> "ACCEPTEE";
        };
        r.setStatut(refs.ref(StatutReclamation.class, statut));
        reclamations.save(r);
        // Remplacement attendu alors que la DA était déjà clôturée : elle est rouverte pour que le magasinier
        // puisse remettre les unités de remplacement au département (elle se reclôture après la remise).
        DemandeAchat da = r.getBcLigne().getDaLigne().getDemande();
        if ("REMPLACEMENT_EN_ATTENTE".equals(statut) && da.estStatut("CLOTUREE")) {
            da.setStatut(refs.ref(StatutDa.class, "EN_TRAITEMENT_ACHAT"));
            da.setDateModification(LocalDateTime.now());
            journal.historiser(DemandeAchatService.ENTITE, da.getId(), "REOUVERTURE", fournisseurId,
                    "Remplacement attendu pour la réclamation " + r.getNumero());
        }
        journal.historiser(ENTITE, id, "REPONSE_FOURNISSEUR", fournisseurId, solution.getCode() + " : " + texte.trim());
        journal.notifierDirecteurAchat("Réponse du fournisseur : " + r.getNumero(), solution.getLibelle() + " — " + texte.trim(), "/achat/reclamations/" + id);
        if ("REMPLACEMENT_EN_ATTENTE".equals(statut)) journal.notifierRole("Magasinier", "Remplacement attendu : " + r.getNumero(),
                "Le fournisseur va livrer " + StockAchatService.fmt(r.getQuantite()) + " " + r.getArticle().getDesignation() + " en remplacement.",
                "/achat/receptions/commande/" + r.getBcLigne().getBonCommande().getId());
        receptions.majStatutBc(r.getBcLigne().getBonCommande(), fournisseurId);
    }

    /** Suite donnée par le Directeur Achat à la dernière réponse : acceptée, ou contestée (le fournisseur doit répondre à nouveau). */
    @Transactional
    public void traiterReponse(Long id, boolean accepter, String commentaire, Integer directeurAchatId) {
        Reclamation r = reclamation(id);
        ReponseReclamation rep = r.getDerniereReponse();
        if (rep == null || !rep.getStatutDecision().est("PROPOSEE")) throw new IllegalStateException("Aucune proposition du fournisseur à traiter.");
        if (!accepter && (commentaire == null || commentaire.isBlank())) throw new IllegalArgumentException("Expliquez pourquoi la proposition est contestée.");
        rep.setStatutDecision(refs.ref(StatutDecisionReponse.class, accepter ? "ACCEPTEE" : "REFUSEE"));
        reponses.save(rep);
        if (!accepter) {
            r.setStatut(refs.ref(StatutReclamation.class, "EN_ATTENTE_REPONSE"));
            reclamations.save(r);
            journal.notifierFournisseur(r.getFournisseur().getId(), "Réclamation " + r.getNumero() + " : proposition contestée",
                    commentaire.trim(), "/achat/fournisseur/reclamations/" + id);
        }
        journal.historiser(ENTITE, id, accepter ? "PROPOSITION_ACCEPTEE" : "PROPOSITION_CONTESTEE", directeurAchatId,
                commentaire == null ? null : commentaire.trim());
        receptions.majStatutBc(r.getBcLigne().getBonCommande(), directeurAchatId);
        if (accepter) cloturerDaSiServie(r, directeurAchatId);
    }

    /** Un avoir / remboursement accepté peut solder la dernière quantité attendue par le département : la DA est alors clôturée. */
    private void cloturerDaSiServie(Reclamation r, Integer acteurId) {
        reclamations.flush();
        stock.cloturerSiServie(r.getBcLigne().getDaLigne().getDemande(), acteurId);
    }

    /** Clôture : réparation / remboursement réalisés, refus admis, etc. */
    @Transactional
    public void resoudre(Long id, String commentaire, Integer directeurAchatId) {
        Reclamation r = reclamation(id);
        if (!(r.estStatut("ACCEPTEE") || r.estStatut("REFUSEE") || r.estStatut("REMPLACEMENT_EN_ATTENTE")))
            throw new IllegalStateException("Cette réclamation ne peut pas être clôturée maintenant.");
        if (commentaire == null || commentaire.isBlank()) throw new IllegalArgumentException("Indiquez comment la réclamation a été résolue.");
        r.setStatut(refs.ref(StatutReclamation.class, "RESOLUE"));
        reclamations.save(r);
        journal.historiser(ENTITE, id, "RESOLUTION", directeurAchatId, commentaire.trim());
        receptions.majStatutBc(r.getBcLigne().getBonCommande(), directeurAchatId);
        cloturerDaSiServie(r, directeurAchatId);
    }

    /** Appelé quand un avoir lié à la réclamation est enregistré par la Finance. */
    @Transactional
    public void resoudreParAvoir(Long id, String numeroAvoir, Integer financeId) {
        Reclamation r = reclamation(id);
        if (r.estStatut("RESOLUE") || r.estStatut("ANNULEE")) return;
        r.setStatut(refs.ref(StatutReclamation.class, "RESOLUE"));
        reclamations.save(r);
        journal.historiser(ENTITE, id, "RESOLUTION_AVOIR", financeId, "Avoir " + numeroAvoir + " enregistré");
        receptions.majStatutBc(r.getBcLigne().getBonCommande(), financeId);
        cloturerDaSiServie(r, financeId);
    }

    private Responsable responsable(Integer id) {
        return responsables.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }
}
