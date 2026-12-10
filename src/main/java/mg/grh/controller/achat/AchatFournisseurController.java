package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.DevisForm;
import mg.grh.model.achat.BonCommande;
import mg.grh.model.achat.ConsultationFournisseur;
import mg.grh.model.achat.Reclamation;
import mg.grh.model.achat.ref.SolutionProposee;
import mg.grh.service.achat.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Espace fournisseur. L'identité vient toujours de la session (responsable de rôle Fournisseur) ;
 * chaque donnée est filtrée sur cet identifiant. Le fournisseur ne voit jamais les devis ni les prix des concurrents.
 */
@Controller
@RequestMapping("/achat/fournisseur")
public class AchatFournisseurController {

    private final AchatAcces acces;
    private final ConsultationAchatService consultations;
    private final BonCommandeService commandes;
    private final ReceptionAchatService receptions;
    private final ReclamationAchatService reclamations;
    private final FactureAchatService factures;
    private final PaiementAchatService paiements;
    private final ReferenceAchatService refs;
    private final FichierAchatService fichiers;

    public AchatFournisseurController(AchatAcces acces, ConsultationAchatService consultations, BonCommandeService commandes,
            ReceptionAchatService receptions, ReclamationAchatService reclamations, FactureAchatService factures,
            PaiementAchatService paiements, ReferenceAchatService refs, FichierAchatService fichiers) {
        this.acces = acces; this.consultations = consultations; this.commandes = commandes; this.receptions = receptions;
        this.reclamations = reclamations; this.factures = factures; this.paiements = paiements; this.refs = refs; this.fichiers = fichiers;
    }

    @GetMapping("/consultations")
    public String consultations(HttpSession session, Model model) {
        model.addAttribute("invitations", consultations.invitationsDuFournisseur(acces.fournisseur(session).getId()));
        return "achat/fournisseur/consultations";
    }

    @GetMapping("/consultations/{cfId}")
    public String consultation(@PathVariable Long cfId, HttpSession session, Model model) {
        ConsultationFournisseur cf = invitation(cfId, acces.fournisseur(session).getId());
        model.addAttribute("invitation", cf);
        model.addAttribute("lignes", consultations.lignesAConsulter(cf.getConsultation().getDemande()));
        model.addAttribute("formulaire", new DevisForm());
        model.addAttribute("action", "/achat/fournisseur/consultations/" + cfId);
        model.addAttribute("retour", "/achat/fournisseur/consultations");
        model.addAttribute("ouverte", cf.getConsultation().estStatut("EN_COURS") && cf.getDevis() == null && !cf.estStatut("REFUSE"));
        return "achat/fournisseur/consultation";
    }

    @PostMapping("/consultations/{cfId}")
    public String deposerDevis(@PathVariable Long cfId, @ModelAttribute DevisForm formulaire, @RequestParam(name = "pdf", required = false) MultipartFile pdf,
            HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.fournisseur(session);
        invitation(cfId, p.getId());
        String chemin = fichiers.enregistrerPdf(pdf, "devis", "Devis original");
        consultations.enregistrerDevis(cfId, formulaire, chemin, p.getId(), true);
        ra.addFlashAttribute("succes", "Votre devis a été transmis au service achat.");
        return "redirect:/achat/fournisseur/consultations/" + cfId;
    }

    @PostMapping("/consultations/{cfId}/decliner")
    public String decliner(@PathVariable Long cfId, @RequestParam(required = false) String commentaire, HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.fournisseur(session);
        invitation(cfId, p.getId());
        consultations.changerStatutInvitation(cfId, "REFUSE", p.getId(), commentaire);
        ra.addFlashAttribute("succes", "Vous avez décliné cette consultation.");
        return "redirect:/achat/fournisseur/consultations";
    }

    @GetMapping("/commandes")
    public String commandes(HttpSession session, Model model) {
        model.addAttribute("commandes", commandes.commandesDuFournisseur(acces.fournisseur(session).getId()));
        return "achat/fournisseur/commandes";
    }

    @GetMapping("/commandes/{id}")
    public String commande(@PathVariable Long id, HttpSession session, Model model) {
        BonCommande bc = commandes.commandeDuFournisseur(id, acces.fournisseur(session).getId());
        model.addAttribute("bc", bc);
        model.addAttribute("confirmations", commandes.confirmations(id));
        model.addAttribute("etat", receptions.etatLignes(bc));
        model.addAttribute("receptions", receptions.receptionsDe(id));
        return "achat/fournisseur/commande";
    }

    @PostMapping("/commandes/{id}/reponse")
    public String repondre(@PathVariable Long id, @RequestParam String decision, @RequestParam(required = false) String commentaire,
            HttpSession session, RedirectAttributes ra) {
        if (!java.util.Set.of("CONFIRMEE", "REFUSEE", "MODIFICATION_DEMANDEE").contains(decision)) throw new IllegalArgumentException("Décision invalide.");
        commandes.repondre(id, acces.fournisseur(session).getId(), decision, commentaire);
        ra.addFlashAttribute("succes", switch (decision) {
            case "CONFIRMEE" -> "Commande confirmée. Livrez avec votre bon de livraison.";
            case "REFUSEE" -> "Commande refusée.";
            default -> "Demande de modification transmise au service achat.";
        });
        return "redirect:/achat/fournisseur/commandes/" + id;
    }

    @GetMapping("/reclamations")
    public String reclamations(HttpSession session, Model model) {
        model.addAttribute("reclamations", reclamations.duFournisseur(acces.fournisseur(session).getId()));
        return "achat/fournisseur/reclamations";
    }

    @GetMapping("/reclamations/{id}")
    public String reclamation(@PathVariable Long id, HttpSession session, Model model) {
        Reclamation r = reclamations.ouvrirParFournisseur(id, acces.fournisseur(session).getId());
        model.addAttribute("reclamation", r);
        model.addAttribute("solutions", refs.liste(SolutionProposee.class));
        return "achat/fournisseur/reclamation";
    }

    @PostMapping("/reclamations/{id}")
    public String repondreReclamation(@PathVariable Long id, @RequestParam Long solutionId, @RequestParam(required = false) String reponse,
            HttpSession session, RedirectAttributes ra) {
        reclamations.repondre(id, acces.fournisseur(session).getId(), solutionId, reponse);
        ra.addFlashAttribute("succes", "Réponse transmise au Directeur Achat.");
        return "redirect:/achat/fournisseur/reclamations/" + id;
    }

    @GetMapping("/factures")
    public String factures(HttpSession session, Model model) {
        Integer id = acces.fournisseur(session).getId();
        var liste = factures.facturesDuFournisseur(id);
        model.addAttribute("factures", liste);
        model.addAttribute("situations", liste.stream().collect(java.util.stream.Collectors.toMap(f -> f.getId(), factures::situation)));
        model.addAttribute("paiements", paiements.paiementsDuFournisseur(id));
        return "achat/fournisseur/factures";
    }

    private ConsultationFournisseur invitation(Long cfId, Integer fournisseurId) {
        ConsultationFournisseur cf = consultations.invitation(cfId);
        if (!cf.getFournisseur().getId().equals(fournisseurId)) throw new SecurityException("Cette consultation ne vous est pas adressée.");
        return cf;
    }
}
