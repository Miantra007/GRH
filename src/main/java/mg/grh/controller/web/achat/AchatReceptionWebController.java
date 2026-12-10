package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.LigneReception;
import mg.grh.dto.achat.ReceptionForm;
import mg.grh.model.achat.BonCommande;
import mg.grh.model.achat.BonReception;
import mg.grh.service.achat.ReceptionLivraisonService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** Module 6 : écrans du bon de livraison, de la réception et du reste à livrer. */
@Controller @RequestMapping("/achat/receptions")
public class AchatReceptionWebController {

    private final ReceptionLivraisonService service;
    public AchatReceptionWebController(ReceptionLivraisonService service) { this.service = service; }

    @GetMapping public String liste(HttpSession session, Model model) {
        autorise(session, "MAGASINIER", "ACHETEUR", "DIRECTEUR", "DG");
        model.addAttribute("receptions", service.receptions());
        model.addAttribute("commandes", service.commandesALivrer());
        model.addAttribute("peutRecevoir", "MAGASINIER".equals(user(session).getType()));
        return "achat/receptions/liste";
    }

    /** 6.3 : suivi du RAL d'un BC, livraison par livraison. */
    @GetMapping("/commande/{bcId}") public String commande(@PathVariable Integer bcId, HttpSession session, Model model) {
        autorise(session, "MAGASINIER", "ACHETEUR", "DIRECTEUR", "DG");
        BonCommande bc = service.commande(bcId);
        List<LigneReception> lignes = service.etatLignes(bcId);
        model.addAttribute("commande", bc);
        model.addAttribute("lignes", lignes);
        model.addAttribute("livraisons", service.livraisons(bcId));
        model.addAttribute("receptions", service.receptions(bcId));
        model.addAttribute("ralTotal", service.ralTotal(bcId));
        model.addAttribute("peutRecevoir", "MAGASINIER".equals(user(session).getType())
                && List.of("ENVOYE", "PARTIEL").contains(bc.getStatutBc().getLibelle()));
        return "achat/receptions/commande";
    }

    /** 6.1 : le livreur remet le BL, le magasinier saisit la réception correspondante. */
    @GetMapping("/commande/{bcId}/nouveau") public String nouveau(@PathVariable Integer bcId, HttpSession session,
            Model model, RedirectAttributes ra) {
        try {
            magasinier(session);
            BonCommande bc = service.commande(bcId);
            List<LigneReception> lignes = service.etatLignes(bcId);
            ReceptionForm form = new ReceptionForm();
            form.setDateLivraison(LocalDate.now());
            for (LigneReception l : lignes) {
                ReceptionForm.Ligne e = new ReceptionForm.Ligne();
                e.setBcLigneId(l.getLigne().getId());
                form.getLignes().add(e);
            }
            model.addAttribute("commande", bc);
            model.addAttribute("lignes", lignes);
            model.addAttribute("formulaire", form);
            return "achat/receptions/nouveau";
        } catch (RuntimeException e) {
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/receptions";
        }
    }

    @PostMapping("/commande/{bcId}") public String enregistrer(@PathVariable Integer bcId, HttpSession session,
            @ModelAttribute("formulaire") ReceptionForm form, RedirectAttributes ra) {
        try {
            BonReception br = service.enregistrer(bcId, magasinier(session).getId(), form);
            ra.addFlashAttribute("succes", "Réception " + br.getNumero() + " enregistrée en brouillon. Validez-la pour mettre le stock à jour.");
            return "redirect:/achat/receptions/" + br.getId();
        } catch (RuntimeException e) {
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/receptions/commande/" + bcId + "/nouveau";
        }
    }

    /** 6.2 : contrôle du BL face au bon de réception, qualité et quantité. */
    @GetMapping("/{brId}") public String detail(@PathVariable Integer brId, HttpSession session, Model model) {
        SessionUser u = autorise(session, "MAGASINIER", "ACHETEUR", "DIRECTEUR", "DG");
        BonReception br = service.reception(brId);
        model.addAttribute("reception", br);
        model.addAttribute("commande", br.getBonCommande());
        model.addAttribute("lignes", service.etatLignes(br.getBonCommande().getId()));
        model.addAttribute("ralTotal", service.ralTotal(br.getBonCommande().getId()));
        model.addAttribute("peutValider", "MAGASINIER".equals(u.getType()) && br.estBrouillon()
                && br.getMagasinier().getId().equals(u.getId()));
        return "achat/receptions/detail";
    }

    @PostMapping("/{brId}/valider") public String valider(@PathVariable Integer brId, HttpSession session, RedirectAttributes ra) {
        try {
            service.valider(brId, magasinier(session).getId());
            ra.addFlashAttribute("succes", "Réception validée : le stock a été augmenté de la seule quantité acceptée.");
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/receptions/" + brId;
    }

    @PostMapping("/{brId}/annuler") public String annuler(@PathVariable Integer brId, HttpSession session, RedirectAttributes ra) {
        try {
            service.annuler(brId, magasinier(session).getId());
            ra.addFlashAttribute("succes", "Réception annulée.");
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/receptions/" + brId;
    }

    private SessionUser user(HttpSession s) {
        Object u = s.getAttribute("user");
        if (u instanceof SessionUser v) return v;
        throw new SecurityException("Connexion requise.");
    }
    private SessionUser autorise(HttpSession s, String... types) {
        SessionUser u = user(s);
        if (Arrays.asList(types).contains(u.getType())) return u;
        throw new SecurityException("Accès réservé aux acteurs des réceptions.");
    }
    private SessionUser magasinier(HttpSession s) { return autorise(s, "MAGASINIER"); }
    private String message(RuntimeException e) { return e.getMessage() == null ? "Une erreur est survenue." : e.getMessage(); }
}
