package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.BcVersionForm;
import mg.grh.model.achat.BcVersion;
import mg.grh.model.achat.BonCommande;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.service.achat.BonCommandeService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.util.*;

@Controller @RequestMapping("/achat/commandes")
public class AchatBonCommandeWebController {
    private final BonCommandeService service;
    public AchatBonCommandeWebController(BonCommandeService service){this.service=service;}

    @GetMapping public String liste(HttpSession session,Model model){autorise(session,"ACHETEUR","DIRECTEUR","DG");model.addAttribute("commandes",service.commandes());return "achat/commandes/liste";}
    @GetMapping("/nouveau") public String nouveau(HttpSession session,Model model){acheteur(session);model.addAttribute("demandes",service.demandesApprouvees());return "achat/commandes/nouveau";}
    @PostMapping public String creer(HttpSession session,@RequestParam Integer daId,@RequestParam(required=false) String conditions,RedirectAttributes ra){
        try{BonCommande bc=service.creer(daId,acheteur(session).getId(),conditions);ra.addFlashAttribute("succes","BC "+bc.getNumero()+" créé en version 1, en attente d'approbation.");return "redirect:/achat/commandes/"+bc.getId();}
        catch(RuntimeException e){ra.addFlashAttribute("erreur",message(e));return "redirect:/achat/commandes/nouveau";}
    }
    @GetMapping("/{id}") public String detail(@PathVariable Integer id,HttpSession session,Model model){autorise(session,"ACHETEUR","DIRECTEUR","DG");BonCommande bc=service.commande(id);model.addAttribute("commande",bc);model.addAttribute("versions",bc.getVersions());model.addAttribute("peutAcheter","ACHETEUR".equals(user(session).getType())&&bc.getAcheteur().getId().equals(user(session).getId()));return "achat/commandes/detail";}
    @GetMapping("/{id}/avenant") public String avenant(@PathVariable Integer id,HttpSession session,Model model,RedirectAttributes ra){
        try{acheteur(session);BonCommande bc=service.commande(id);BcVersion courant=service.versionCourante(id);BcVersionForm f=new BcVersionForm();f.setConditions(bc.getConditions());
            for(var l:courant.getLignes()){var e=new BcVersionForm.Ligne();e.setBcLigneId(l.getLigne().getId());e.setQuantite(l.getQuantite());e.setPrixUnitaire(l.getPrixUnitaire());e.setTauxTvaId(l.getTauxTva().getId());f.getLignes().add(e);}
            model.addAttribute("commande",bc);model.addAttribute("formulaire",f);model.addAttribute("lignes",courant.getLignes());model.addAttribute("tauxTva",service.tauxTva());return "achat/commandes/avenant";
        }catch(RuntimeException e){ra.addFlashAttribute("erreur",message(e));return "redirect:/achat/commandes/"+id;}
    }
    @PostMapping("/{id}/avenant") public String creerAvenant(@PathVariable Integer id,HttpSession session,@ModelAttribute("formulaire") BcVersionForm form,RedirectAttributes ra){
        try{acheteur(session);BcVersion v=service.creerAvenant(id,user(session).getId(),form);ra.addFlashAttribute("succes","Avenant v"+v.getNoVersion()+" créé. Il doit être soumis puis approuvé.");return "redirect:/achat/commandes/"+id;}
        catch(RuntimeException e){ra.addFlashAttribute("erreur",message(e));return "redirect:/achat/commandes/"+id;}
    }
    @PostMapping("/version/{versionId}/soumettre") public String soumettre(@PathVariable Integer versionId,HttpSession session,RedirectAttributes ra){
        try{service.soumettreApprobation(versionId,acheteur(session).getId());ra.addFlashAttribute("succes","Version soumise à approbation.");}catch(RuntimeException e){ra.addFlashAttribute("erreur",message(e));}
        return "redirect:/achat/commandes/version/"+versionId;
    }
    @GetMapping("/version/{versionId}") public String version(@PathVariable Integer versionId,HttpSession session,Model model){
        autorise(session,"ACHETEUR","DIRECTEUR","DG");BcVersion v=service.version(versionId);model.addAttribute("version",v);model.addAttribute("commande",v.getBonCommande());
        model.addAttribute("historique",service.historique(versionId));model.addAttribute("peutDecider","DIRECTEUR".equals(user(session).getType())||"DG".equals(user(session).getType()));
        model.addAttribute("peutSoumettre","ACHETEUR".equals(user(session).getType())&&v.getCreateur().getId().equals(user(session).getId()));return "achat/commandes/version";
    }
    @PostMapping("/version/{versionId}/decision") public String decision(@PathVariable Integer versionId,HttpSession session,@RequestParam boolean approuver,@RequestParam(required=false) String motif,RedirectAttributes ra){
        try{service.deciderVersion(versionId,autorise(session,"DIRECTEUR","DG").getId(),approuver,motif);ra.addFlashAttribute("succes",approuver?"Approbation de la version enregistrée.":"Version rejetée.");}
        catch(RuntimeException e){ra.addFlashAttribute("erreur",message(e));}return "redirect:/achat/commandes/version/"+versionId;
    }
    @PostMapping("/{id}/envoyer") public String envoyer(@PathVariable Integer id,HttpSession session,RedirectAttributes ra){
        try{service.envoyer(id,acheteur(session).getId());ra.addFlashAttribute("succes","BC approuvé et marqué comme envoyé au fournisseur.");}
        catch(RuntimeException e){ra.addFlashAttribute("erreur",message(e));}return "redirect:/achat/commandes/"+id;
    }
    private SessionUser user(HttpSession s){Object u=s.getAttribute("user");if(u instanceof SessionUser v)return v;throw new SecurityException("Connexion requise.");}
    private SessionUser autorise(HttpSession s,String...types){SessionUser u=user(s);if(Arrays.asList(types).contains(u.getType()))return u;throw new SecurityException("Accès réservé aux acteurs des bons de commande.");}
    private SessionUser acheteur(HttpSession s){return autorise(s,"ACHETEUR");}
    private String message(RuntimeException e){return e.getMessage()==null?"Une erreur est survenue.":e.getMessage();}
}
