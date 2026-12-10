package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.ParametresApprobationForm;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.model.achat.Proforma;
import mg.grh.service.achat.ValidationAchatService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.math.BigDecimal;

@Controller @RequestMapping("/achat/validation")
public class AchatValidationWebController {
    private final ValidationAchatService service;
    public AchatValidationWebController(ValidationAchatService service) { this.service=service; }

    @GetMapping public String liste(HttpSession session, Model model) {
        autorise(session,"FINANCE","DG","DIRECTEUR"); model.addAttribute("demandes",service.demandes()); return "achat/validation/liste";
    }
    @GetMapping("/parametres") public String parametres(HttpSession session,Model model) {
        autorise(session,"DG"); ParametresApprobationForm form=new ParametresApprobationForm(); form.setCumulatif(service.cumulatif());
        for(var niveau:service.niveaux()) { var ligne=new ParametresApprobationForm.Niveau(); ligne.setNiveau(niveau.getNiveau()); ligne.setLibelle(niveau.getLibelle()); ligne.setMontantMax(niveau.getMontantMax()); form.getNiveaux().add(ligne); }
        model.addAttribute("formulaire",form); return "achat/validation/parametres";
    }
    @PostMapping("/parametres") public String enregistrerParametres(HttpSession session,@ModelAttribute("formulaire") ParametresApprobationForm form,Model model,RedirectAttributes ra) {
        try { service.enregistrerParametres(autorise(session,"DG").getId(),form); ra.addFlashAttribute("succes","Seuils et mode d'approbation mis à jour."); return "redirect:/achat/validation/parametres"; }
        catch(RuntimeException e) { model.addAttribute("erreur",message(e)); model.addAttribute("formulaire",form); return "achat/validation/parametres"; }
    }
    @GetMapping("/{id}") public String detail(@PathVariable Integer id,HttpSession session,Model model) {
        SessionUser user=autorise(session,"FINANCE","DG","DIRECTEUR");
        DemandeAchat da=service.demande(id); model.addAttribute("demande",da); model.addAttribute("offres",service.offres(id));
        model.addAttribute("budget",service.budget(id).orElse(null)); model.addAttribute("historique",service.historique(id));
        model.addAttribute("peutConfirmer","FINANCE".equals(user.getType())); model.addAttribute("peutChoisir","DG".equals(user.getType()));
        model.addAttribute("peutApprouver", "DIRECTEUR".equals(user.getType())||"DG".equals(user.getType())); return "achat/validation/detail";
    }
    @PostMapping("/{id}/budget") public String budget(@PathVariable Integer id,HttpSession session,@RequestParam BigDecimal montant,
            @RequestParam(defaultValue="false") boolean disponible,@RequestParam(required=false) String commentaire,RedirectAttributes ra) {
        try { service.confirmerBudget(id,autorise(session,"FINANCE").getId(),montant,disponible,commentaire); ra.addFlashAttribute("succes","Confirmation budgétaire enregistrée."); }
        catch(RuntimeException e) { ra.addFlashAttribute("erreur",message(e)); } return "redirect:/achat/validation/"+id;
    }
    @PostMapping("/{id}/choix") public String choix(@PathVariable Integer id,HttpSession session,@RequestParam Integer proformaId,
            @RequestParam(required=false) String motif,RedirectAttributes ra) {
        try { service.choisirOffre(id,autorise(session,"DG").getId(),proformaId,motif); ra.addFlashAttribute("succes","Choix du fournisseur enregistré."); }
        catch(RuntimeException e) { ra.addFlashAttribute("erreur",message(e)); } return "redirect:/achat/validation/"+id;
    }
    @PostMapping("/{id}/decision") public String decision(@PathVariable Integer id,HttpSession session,@RequestParam boolean approuver,
            @RequestParam(required=false) String motif,RedirectAttributes ra) {
        try { service.decider(id,autorise(session,"DIRECTEUR","DG").getId(),approuver,motif); ra.addFlashAttribute("succes",approuver?"Approbation enregistrée.":"Rejet enregistré."); }
        catch(RuntimeException e) { ra.addFlashAttribute("erreur",message(e)); } return "redirect:/achat/validation/"+id;
    }
    private SessionUser autorise(HttpSession session,String... roles) {
        Object value=session.getAttribute("user");
        if(value instanceof SessionUser u && java.util.Arrays.asList(roles).contains(u.getType())) return u;
        throw new SecurityException("Accès réservé aux acteurs de la validation des achats.");
    }
    private String message(RuntimeException e) { return e.getMessage()==null?"Une erreur est survenue.":e.getMessage(); }
}
