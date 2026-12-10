package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.FactureForm;
import mg.grh.dto.achat.LigneFacturable;
import mg.grh.dto.achat.ToleranceFactureForm;
import mg.grh.model.achat.FactureFournisseur;
import mg.grh.model.achat.ToleranceFacture;
import mg.grh.service.achat.FactureAchatService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** Module 7 : écrans de la facture fournisseur et du rapprochement à 3 pièces. */
@Controller @RequestMapping("/achat/factures")
public class AchatFactureWebController {

    private final FactureAchatService service;
    public AchatFactureWebController(FactureAchatService service) { this.service = service; }

    @GetMapping public String liste(HttpSession session, Model model) {
        SessionUser u = autorise(session, "COMPTABLE", "FINANCE", "ACHETEUR", "DG");
        model.addAttribute("factures", service.factures());
        model.addAttribute("tolerance", service.tolerance());
        model.addAttribute("peutSaisir", "COMPTABLE".equals(u.getType()));
        return "achat/factures/liste";
    }

    /** 7.3 : écran de configuration des tolérances de prix et de quantité. */
    @GetMapping("/parametres") public String parametres(HttpSession session, Model model) {
        autorise(session, "FINANCE", "DG");
        ToleranceFacture t = service.tolerance();
        ToleranceFactureForm form = new ToleranceFactureForm();
        form.setTolerancePrixPct(t.getTolerancePrixPct());
        form.setToleranceQtePct(t.getToleranceQtePct());
        model.addAttribute("formulaire", form);
        model.addAttribute("tolerance", t);
        return "achat/factures/parametres";
    }

    @PostMapping("/parametres") public String enregistrerParametres(HttpSession session,
            @ModelAttribute("formulaire") ToleranceFactureForm form, Model model, RedirectAttributes ra) {
        try {
            service.enregistrerTolerance(autorise(session, "FINANCE", "DG").getId(), form);
            ra.addFlashAttribute("succes", "Tolérances du rapprochement mises à jour.");
            return "redirect:/achat/factures/parametres";
        } catch (RuntimeException e) {
            model.addAttribute("erreur", message(e));
            model.addAttribute("formulaire", form);
            model.addAttribute("tolerance", service.tolerance());
            return "achat/factures/parametres";
        }
    }

    /** 7.1 : saisie d'une facture fournisseur sur un BC déjà réceptionné. */
    @GetMapping("/nouveau") public String nouveau(@RequestParam(required = false) Integer bcId, HttpSession session,
            Model model, RedirectAttributes ra) {
        try {
            comptable(session);
            model.addAttribute("commandes", service.commandesFacturables());
            model.addAttribute("tauxTva", service.tauxTva());
            if (bcId != null) {
                List<LigneFacturable> lignes = service.lignesFacturables(bcId);
                FactureForm form = new FactureForm();
                form.setBcId(bcId);
                form.setDateFacture(LocalDate.now());
                for (LigneFacturable l : lignes) {
                    FactureForm.Ligne e = new FactureForm.Ligne();
                    e.setBcLigneId(l.getLigne().getId());
                    e.setFacturee(l.getQteFacturable().signum() > 0);
                    e.setQuantiteFacturee(l.getQteFacturable());
                    e.setPrixUnitaire(l.getPrixBc());
                    e.setTauxTvaId(l.getTauxTva() == null ? null : l.getTauxTva().getId());
                    form.getLignes().add(e);
                }
                model.addAttribute("formulaire", form);
                model.addAttribute("lignes", lignes);
                model.addAttribute("commande", lignes.isEmpty() ? null : lignes.get(0).getLigne().getBonCommande());
            }
            return "achat/factures/nouveau";
        } catch (RuntimeException e) {
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/factures";
        }
    }

    @PostMapping public String enregistrer(HttpSession session, @ModelAttribute("formulaire") FactureForm form, RedirectAttributes ra) {
        try {
            FactureFournisseur f = service.enregistrer(comptable(session).getId(), form);
            ra.addFlashAttribute("succes", "Facture " + f.getNumeroInterne() + " enregistrée. Lancez le rapprochement à 3 pièces.");
            return "redirect:/achat/factures/" + f.getId();
        } catch (RuntimeException e) {
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/factures/nouveau" + (form != null && form.getBcId() != null ? "?bcId=" + form.getBcId() : "");
        }
    }

    /** 7.2 et 7.6 : comparaison ligne par ligne, montants HT / TVA / TTC et part bloquée. */
    @GetMapping("/{id}") public String detail(@PathVariable Integer id, HttpSession session, Model model) {
        SessionUser u = autorise(session, "COMPTABLE", "FINANCE", "ACHETEUR", "DG");
        FactureFournisseur f = service.facture(id);
        model.addAttribute("facture", f);
        model.addAttribute("commande", f.getBonCommande());
        model.addAttribute("resultat", service.rapprochement(id));
        model.addAttribute("peutRapprocher", List.of("COMPTABLE", "FINANCE").contains(u.getType())
                && !Boolean.TRUE.equals(f.getAnnulee()) && !f.estException() && "A_PAYER".equals(f.getStatutPaiement().getLibelle()));
        model.addAttribute("peutResoudre", "FINANCE".equals(u.getType()) && f.estBloquee() && !Boolean.TRUE.equals(f.getAnnulee()));
        return "achat/factures/detail";
    }

    @PostMapping("/{id}/rapprocher") public String rapprocher(@PathVariable Integer id, HttpSession session, RedirectAttributes ra) {
        try {
            boolean conforme = service.rapprocher(id, autorise(session, "COMPTABLE", "FINANCE").getId());
            ra.addFlashAttribute(conforme ? "succes" : "erreur", conforme
                    ? "Rapprochement conforme : la facture peut être comptabilisée puis payée."
                    : "Facture non conforme : le paiement est bloqué.");
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/factures/" + id;
    }

    /** 7.5 : exception motivée autorisée par la finance. */
    @PostMapping("/{id}/exception") public String exception(@PathVariable Integer id, HttpSession session,
            @RequestParam(required = false) String motif, RedirectAttributes ra) {
        try {
            service.autoriserException(id, autorise(session, "FINANCE").getId(), motif);
            ra.addFlashAttribute("succes", "Exception motivée enregistrée : la facture devient payable.");
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/factures/" + id;
    }

    /** 7.5 : autre issue du litige, la facture est rejetée au fournisseur. */
    @PostMapping("/{id}/annuler") public String annuler(@PathVariable Integer id, HttpSession session,
            @RequestParam(required = false) String motif, RedirectAttributes ra) {
        try {
            service.annuler(id, autorise(session, "FINANCE", "COMPTABLE").getId(), motif);
            ra.addFlashAttribute("succes", "Facture rejetée au fournisseur : la quantité redevient facturable.");
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/factures/" + id;
    }

    private SessionUser user(HttpSession s) {
        Object u = s.getAttribute("user");
        if (u instanceof SessionUser v) return v;
        throw new SecurityException("Connexion requise.");
    }
    private SessionUser autorise(HttpSession s, String... types) {
        SessionUser u = user(s);
        if (Arrays.asList(types).contains(u.getType())) return u;
        throw new SecurityException("Accès réservé aux acteurs de la facturation.");
    }
    private SessionUser comptable(HttpSession s) { return autorise(s, "COMPTABLE"); }
    private String message(RuntimeException e) { return e.getMessage() == null ? "Une erreur est survenue." : e.getMessage(); }
}
