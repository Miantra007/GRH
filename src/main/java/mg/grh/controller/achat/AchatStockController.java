package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.ControleStockForm;
import mg.grh.dto.achat.LigneStock;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.service.achat.DemandeAchatService;
import mg.grh.service.achat.StockAchatService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;

/** Étape 3 : état du stock, contrôle des DA approuvées (Directeur Achat), distribution interne (Magasinier). */
@Controller
@RequestMapping("/achat/stock")
public class AchatStockController {

    private final AchatAcces acces;
    private final StockAchatService service;
    private final DemandeAchatService demandes;

    public AchatStockController(AchatAcces acces, StockAchatService service, DemandeAchatService demandes) {
        this.acces = acces; this.service = service; this.demandes = demandes;
    }

    @GetMapping
    public String etat(HttpSession session, Model model) {
        acces.suivi(session);
        model.addAttribute("etat", service.etat());
        model.addAttribute("mouvements", service.derniersMouvements());
        model.addAttribute("articles", service.articles());
        return "achat/stock/etat";
    }

    @PostMapping("/ajustement")
    public String ajuster(@RequestParam Long articleId, @RequestParam int sens, @RequestParam BigDecimal quantite,
            @RequestParam(required = false) String commentaire, HttpSession session, RedirectAttributes ra) {
        service.ajuster(articleId, sens, quantite, commentaire, acces.magasinier(session).getId());
        ra.addFlashAttribute("succes", "Ajustement de stock enregistré.");
        return "redirect:/achat/stock";
    }

    @GetMapping("/demandes")
    public String demandesAControler(HttpSession session, Model model) {
        acces.directeurAchat(session);
        model.addAttribute("demandes", service.demandesAControler());
        return "achat/stock/demandes";
    }

    @GetMapping("/demandes/{id}")
    public String controle(@PathVariable Long id, HttpSession session, Model model) {
        acces.directeurAchat(session);
        DemandeAchat da = demandes.demande(id);
        List<LigneStock> lignes = service.proposition(da);
        ControleStockForm f = new ControleStockForm();
        lignes.forEach(l -> {
            ControleStockForm.Ligne x = new ControleStockForm.Ligne();
            x.setDaLigneId(l.getLigne().getId());
            x.setQuantiteServie(l.getQuantiteServie());
            f.getLignes().add(x);
        });
        model.addAttribute("demande", da);
        model.addAttribute("lignes", lignes);
        model.addAttribute("formulaire", f);
        return "achat/stock/controle";
    }

    @PostMapping("/demandes/{id}")
    public String enregistrerControle(@PathVariable Long id, @ModelAttribute("formulaire") ControleStockForm form, HttpSession session,
            RedirectAttributes ra) {
        service.enregistrerControle(id, form, acces.directeurAchat(session).getId());
        DemandeAchat da = demandes.demande(id);
        ra.addFlashAttribute("succes", da.getQuantiteTotaleAAcheter().signum() > 0
                ? "Stock contrôlé : la quantité manquante peut être mise en consultation."
                : "Stock contrôlé : le stock couvre tout le besoin, le magasinier va effectuer la sortie.");
        return "redirect:/achat/demandes/" + id;
    }

    @GetMapping("/distributions")
    public String distributions(HttpSession session, Model model) {
        acces.suivi(session);
        model.addAttribute("lignes", service.distributions());
        return "achat/stock/distributions";
    }

    @PostMapping("/distributions/{daLigneId}")
    public String distribuer(@PathVariable Long daLigneId, @RequestParam BigDecimal quantite, HttpSession session, RedirectAttributes ra) {
        service.distribuer(daLigneId, quantite, acces.magasinier(session).getId());
        ra.addFlashAttribute("succes", "Sortie de stock enregistrée : articles remis au département.");
        return "redirect:/achat/stock/distributions";
    }
}
