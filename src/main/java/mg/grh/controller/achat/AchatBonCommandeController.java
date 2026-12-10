package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.BonCommandeForm;
import mg.grh.model.achat.BonCommande;
import mg.grh.service.achat.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Étape 7 : bon de commande (création depuis le devis retenu, avenant avant envoi, envoi, annulation, impression). */
@Controller
@RequestMapping("/achat/commandes")
public class AchatBonCommandeController {

    private final AchatAcces acces;
    private final BonCommandeService service;
    private final ReceptionAchatService receptions;
    private final FactureAchatService factures;
    private final JournalAchatService journal;

    public AchatBonCommandeController(AchatAcces acces, BonCommandeService service, ReceptionAchatService receptions,
            FactureAchatService factures, JournalAchatService journal) {
        this.acces = acces; this.service = service; this.receptions = receptions; this.factures = factures; this.journal = journal;
    }

    @GetMapping
    public String liste(HttpSession session, Model model) {
        AchatProfil p = acces.suivi(session);
        model.addAttribute("commandes", service.commandes());
        model.addAttribute("aCreer", p.isDirecteurAchat() ? service.consultationsSansBc() : java.util.List.of());
        return "achat/commandes/liste";
    }

    @GetMapping("/a-creer")
    public String aCreer(HttpSession session, Model model) {
        acces.directeurAchat(session);
        model.addAttribute("consultations", service.consultationsSansBc());
        return "achat/commandes/a-creer";
    }

    @PostMapping("/depuis-consultation/{consultationId}")
    public String creer(@PathVariable Long consultationId, HttpSession session, RedirectAttributes ra) {
        BonCommande bc = service.creer(consultationId, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "Bon de commande " + bc.getNumero() + " préparé à partir du devis retenu. Vérifiez-le puis envoyez-le.");
        return "redirect:/achat/commandes/" + bc.getId();
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model) {
        AchatProfil p = acces.suivi(session);
        BonCommande bc = service.commande(id);
        model.addAttribute("bc", bc);
        model.addAttribute("formulaire", formulaire(bc));
        model.addAttribute("confirmations", service.confirmations(id));
        model.addAttribute("receptions", receptions.receptionsDe(id));
        model.addAttribute("etat", receptions.etatLignes(bc));
        model.addAttribute("rla", receptions.rlaTotal(bc));
        model.addAttribute("factures", factures.facturesDe(id));
        model.addAttribute("historique", journal.historique(BonCommandeService.ENTITE, id));
        model.addAttribute("peutModifier", p.isDirecteurAchat() && bc.estStatut("BROUILLON"));
        return "achat/commandes/detail";
    }

    @PostMapping("/{id}")
    public String modifier(@PathVariable Long id, @ModelAttribute BonCommandeForm formulaire, HttpSession session, RedirectAttributes ra) {
        service.modifier(id, formulaire, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "Bon de commande mis à jour.");
        return "redirect:/achat/commandes/" + id;
    }

    @PostMapping("/{id}/envoyer")
    public String envoyer(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        service.envoyer(id, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "Bon de commande envoyé au fournisseur : il doit le confirmer dans son espace.");
        return "redirect:/achat/commandes/" + id;
    }

    @PostMapping("/{id}/annuler")
    public String annuler(@PathVariable Long id, @RequestParam(required = false) String motif, HttpSession session, RedirectAttributes ra) {
        service.annuler(id, motif, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "Bon de commande annulé.");
        return "redirect:/achat/commandes/" + id;
    }

    /** Version imprimable (Ctrl+P → PDF). Accessible au service achat et au fournisseur destinataire. */
    @GetMapping("/{id}/imprimer")
    public String imprimer(@PathVariable Long id, HttpSession session, Model model) {
        AchatProfil p = acces.profil(session);
        BonCommande bc = p.isFournisseur() ? service.commandeDuFournisseur(id, p.getId()) : null;
        if (bc == null) { acces.suivi(session); bc = service.commande(id); }
        model.addAttribute("bc", bc);
        return "achat/commandes/imprimer";
    }

    static BonCommandeForm formulaire(BonCommande bc) {
        BonCommandeForm f = new BonCommandeForm();
        f.setDelaiLivraisonJours(bc.getDelaiLivraisonJours());
        f.setDelaiPaiementJours(bc.getDelaiPaiementJours());
        f.setConditions(bc.getConditions());
        bc.getLignes().forEach(l -> {
            BonCommandeForm.Ligne x = new BonCommandeForm.Ligne();
            x.setBcLigneId(l.getId());
            x.setQuantite(l.getQuantite());
            x.setPrixUnitaire(l.getPrixUnitaire());
            x.setTauxTva(l.getTauxTva());
            f.getLignes().add(x);
        });
        return f;
    }
}
