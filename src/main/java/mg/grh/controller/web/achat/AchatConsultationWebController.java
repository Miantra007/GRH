package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.ParametreConsultationForm;
import mg.grh.dto.achat.ProformaForm;
import mg.grh.model.achat.DaLigne;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.model.achat.ParametreConsultation;
import mg.grh.service.achat.ConsultationFournisseurService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.math.BigDecimal;

@Controller
@RequestMapping("/achat")
public class AchatConsultationWebController {
    private final ConsultationFournisseurService service;
    public AchatConsultationWebController(ConsultationFournisseurService service) { this.service=service; }

    @GetMapping("/stock") public String stock(HttpSession session, Model model) { directeurAchat(session); model.addAttribute("demandes", service.daAServirStock()); return "achat/stock/liste"; }
    @GetMapping("/stock/{id}") public String stockDetail(@PathVariable Integer id, HttpSession session, Model model) { directeurAchat(session); DemandeAchat da=service.demande(id); model.addAttribute("demande",da); model.addAttribute("stocks",service.stocks(da)); return "achat/stock/detail"; }
    @PostMapping("/stock/{id}/verifier") public String verifier(@PathVariable Integer id,HttpSession session,RedirectAttributes ra) { try { service.verifierEtDispatcher(id,directeurAchat(session).getId()); ra.addFlashAttribute("succes","Stock vérifié : la part disponible a été dispatchée vers le département demandeur."); } catch(RuntimeException e){ra.addFlashAttribute("erreur",message(e));} return "redirect:/achat/stock/"+id; }

    @GetMapping("/consultations") public String consultations(HttpSession session, Model model) { utilisateurConsultation(session); model.addAttribute("demandes",service.daAConsulter()); return "achat/consultations/liste"; }
    @GetMapping("/consultations/{id}") public String detail(@PathVariable Integer id,HttpSession session,Model model) { SessionUser user=utilisateurConsultation(session); DemandeAchat da=service.demande(id); model.addAttribute("demande",da); model.addAttribute("comparaisons",service.comparaison(id)); model.addAttribute("parametre",service.parametreCourant()); model.addAttribute("nbOffres",service.proformas(id).size()); model.addAttribute("peutSaisir", "ACHETEUR".equals(user.getType())); model.addAttribute("peutPrioriserDelai", peutPrioriserDelai(user)); model.addAttribute("peutPrioriserMarge", "FINANCE".equals(user.getType())); return "achat/consultations/detail"; }
    @GetMapping("/consultations/{id}/proforma") public String proformaForm(@PathVariable Integer id,HttpSession session,Model model,RedirectAttributes ra) { try { acheteur(session); DemandeAchat da=service.demande(id); java.util.List<DaLigne> lignesAacheter=da.getLignes().stream().filter(l->reliquat(l).signum()>0).toList(); ProformaForm f=new ProformaForm(); lignesAacheter.forEach(l->{ProformaForm.Ligne x=new ProformaForm.Ligne();x.setDaLigneId(l.getId());f.getLignes().add(x);}); model.addAttribute("demande",da);model.addAttribute("lignesAacheter",lignesAacheter);model.addAttribute("formulaire",f);model.addAttribute("fournisseurs",service.fournisseursActifs());return "achat/consultations/proforma-form"; } catch(RuntimeException e){ra.addFlashAttribute("erreur",message(e));return "redirect:/achat/consultations/"+id;} }
    @PostMapping("/consultations/{id}/proforma") public String ajouterProforma(@PathVariable Integer id,@ModelAttribute("formulaire") ProformaForm form,HttpSession session,Model model,RedirectAttributes ra) { try { service.ajouterProforma(id,acheteur(session).getId(),form);ra.addFlashAttribute("succes","Pro-forma enregistré. La recommandation est actualisée dès que le minimum d'offres est atteint.");return "redirect:/achat/consultations/"+id;}catch(RuntimeException e){DemandeAchat da=service.demande(id);model.addAttribute("erreur",message(e));model.addAttribute("demande",da);model.addAttribute("lignesAacheter",da.getLignes().stream().filter(l->reliquat(l).signum()>0).toList());model.addAttribute("fournisseurs",service.fournisseursActifs());return "achat/consultations/proforma-form";} }
    @PostMapping("/consultations/{id}/priorite") public String priorite(@PathVariable Integer id,@RequestParam String priorite,HttpSession session,RedirectAttributes ra) { try { SessionUser user=utilisateurConsultation(session);if("MARGE".equals(priorite) && !"FINANCE".equals(user.getType()))throw new SecurityException("La priorité marge est définie par la Finance.");if("DELAI".equals(priorite) && !peutPrioriserDelai(user))throw new SecurityException("Vous ne pouvez pas définir la priorité délai.");service.definirPriorite(id,priorite);ra.addFlashAttribute("succes","Priorité mise à jour et recommandation recalculée.");}catch(RuntimeException e){ra.addFlashAttribute("erreur",message(e));}return "redirect:/achat/consultations/"+id; }

    @GetMapping("/parametres-consultation") public String parametres(HttpSession session,Model model){acheteur(session);ParametreConsultation p=service.parametreCourant();ParametreConsultationForm f=new ParametreConsultationForm();f.setNbMinFournisseurs(p.getNbMinFournisseurs());f.setSeuilEcartPrixPct(p.getSeuilEcartPrixPct());f.setSeuilEcartDelaiLivraisonJ(p.getSeuilEcartDelaiLivraisonJ());f.setSeuilEcartDelaiPaiementJ(p.getSeuilEcartDelaiPaiementJ());model.addAttribute("formulaire",f);return "achat/consultations/parametres";}
    @PostMapping("/parametres-consultation") public String enregistrerParametres(@ModelAttribute("formulaire") ParametreConsultationForm form,HttpSession session,Model model,RedirectAttributes ra){try{service.enregistrerParametres(acheteur(session).getId(),form);ra.addFlashAttribute("succes","Nouveaux seuils enregistrés.");return "redirect:/achat/parametres-consultation";}catch(RuntimeException e){model.addAttribute("erreur",message(e));return "achat/consultations/parametres";}}

    private BigDecimal reliquat(DaLigne l){return l.getQuantite().subtract(l.getQuantiteDepuisStock()==null?BigDecimal.ZERO:l.getQuantiteDepuisStock());}
    /** Guide.md : le contrôle du stock et le dispatch appartiennent au directeur du service achat. */
    private SessionUser directeurAchat(HttpSession s){Object v=s.getAttribute("user");
        if(v instanceof SessionUser u && "DIRECTEUR".equals(u.getType()) && service.estDirecteurServiceAchat(u.getId()))return u;
        throw new SecurityException("Accès réservé au directeur du service achat.");}
    private SessionUser acheteur(HttpSession s){Object v=s.getAttribute("user");if(v instanceof SessionUser u && "ACHETEUR".equals(u.getType()))return u;throw new SecurityException("Accès réservé à l'acheteur.");}
    private SessionUser utilisateurConsultation(HttpSession s){Object v=s.getAttribute("user");if(v instanceof SessionUser u && ("ACHETEUR".equals(u.getType())||"FINANCE".equals(u.getType())||"DEMANDEUR".equals(u.getType())||"DIRECTEUR".equals(u.getType())))return u;throw new SecurityException("Accès réservé au module de consultation.");}
    private boolean peutPrioriserDelai(SessionUser u){return "ACHETEUR".equals(u.getType())||"DEMANDEUR".equals(u.getType())||"DIRECTEUR".equals(u.getType());}
    private String message(RuntimeException e){return e.getMessage()==null?"Une erreur est survenue.":e.getMessage();}
}
