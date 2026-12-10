package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.AffectationPaiementForm;
import mg.grh.dto.achat.PaiementForm;
import mg.grh.service.achat.PaiementAchatService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/finance/achats/paiements")
public class PaiementAchatController {
    private final PaiementAchatService service;

    public PaiementAchatController(PaiementAchatService service) { this.service = service; }

    @GetMapping
    public String liste(Model model) {
        var factures = service.facturesAPayer();
        PaiementForm formulaire = new PaiementForm();
        for (var facture : factures) {
            AffectationPaiementForm affectation = new AffectationPaiementForm();
            affectation.setIdFacture(((Number) facture.get("id_facture")).intValue());
            formulaire.getAffectations().add(affectation);
        }
        model.addAttribute("factures", factures);
        model.addAttribute("modes", service.modesPaiement());
        model.addAttribute("historique", service.historique());
        model.addAttribute("formulaire", formulaire);
        return "achat/paiements";
    }

    @PostMapping
    public String enregistrer(@ModelAttribute("formulaire") PaiementForm formulaire, HttpSession session, RedirectAttributes ra) {
        try {
            Object user = session.getAttribute("user");
            if (!(user instanceof SessionUser finance) || !"FINANCE".equals(finance.getType()))
                throw new SecurityException("Cette opération est réservée au service Finance.");
            service.enregistrer(formulaire, finance.getId());
            ra.addFlashAttribute("succes", "Paiement enregistré et affecté aux factures sélectionnées.");
        } catch (RuntimeException e) {
            ra.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/finance/achats/paiements";
    }
}
