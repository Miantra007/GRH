package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.DemandeAchatForm;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.repository.DepartementRepository;
import mg.grh.repository.achat.ArticleRepository;
import mg.grh.repository.achat.CentreCoutRepository;
import mg.grh.repository.achat.TypeDemandeRepository;
import mg.grh.service.achat.DemandeAchatService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.Comparator;

@Controller
@RequestMapping("/achat/demandes")
public class AchatDemandeWebController {
    private final DemandeAchatService service;
    private final TypeDemandeRepository typeRepo;
    private final DepartementRepository departementRepo;
    private final CentreCoutRepository centreRepo;
    private final ArticleRepository articleRepo;

    public AchatDemandeWebController(DemandeAchatService service, TypeDemandeRepository typeRepo,
            DepartementRepository departementRepo, CentreCoutRepository centreRepo, ArticleRepository articleRepo) {
        this.service = service; this.typeRepo = typeRepo; this.departementRepo = departementRepo;
        this.centreRepo = centreRepo; this.articleRepo = articleRepo;
    }

    @GetMapping
    public String liste(HttpSession session, Model model) {
        SessionUser user = utilisateurAchat(session);
        model.addAttribute("demandes", service.mesDemandes(user.getId()));
        model.addAttribute("aValider", service.hmpAValider(user.getId()));
        return "achat/demandes/liste";
    }

    @GetMapping("/nouvelle")
    public String nouvelle(HttpSession session, Model model) {
        utilisateurAchat(session);
        DemandeAchatForm form = new DemandeAchatForm(); form.getLignes().add(new DemandeAchatForm.Ligne());
        preparerFormulaire(model, form);
        return "achat/demandes/formulaire";
    }

    @PostMapping
    public String creer(@ModelAttribute("formulaire") DemandeAchatForm form, HttpSession session, Model model, RedirectAttributes ra) {
        try {
            DemandeAchat da = service.creer(utilisateurAchat(session).getId(), form);
            ra.addFlashAttribute("succes", "La demande " + da.getNumero() + " a été enregistrée en brouillon.");
            return "redirect:/achat/demandes/" + da.getId();
        } catch (RuntimeException e) {
            model.addAttribute("erreur", message(e)); preparerFormulaire(model, form);
            return "achat/demandes/formulaire";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Integer id, HttpSession session, Model model) {
        SessionUser user = utilisateurAchat(session);
        DemandeAchat da = service.trouverAccessible(id, user.getId());
        boolean createur = da.getCreateur().getId().equals(user.getId());
        boolean chef = da.getDepartement().getResponsable() != null && da.getDepartement().getResponsable().getId().equals(user.getId());
        model.addAttribute("demande", da); model.addAttribute("peutModifier", createur && da.estBrouillon() && da.getValideurHierarchique() == null);
        model.addAttribute("peutSoumettre", createur && da.estBrouillon());
        model.addAttribute("peutValiderHmp", chef && da.estHmp() && da.estBrouillon() && da.getValideurHierarchique() == null && !createur);
        return "achat/demandes/detail";
    }

    @GetMapping("/{id}/modifier")
    public String modifierFormulaire(@PathVariable Integer id, HttpSession session, Model model, RedirectAttributes ra) {
        try {
            SessionUser user = utilisateurAchat(session);
            DemandeAchat da = service.trouverAccessible(id, user.getId());
            if (!da.getCreateur().getId().equals(user.getId()) || !da.estBrouillon() || da.getValideurHierarchique() != null) throw new SecurityException("Cette DA ne peut plus être modifiée.");
            preparerFormulaire(model, versFormulaire(da)); model.addAttribute("demandeId", id);
            return "achat/demandes/formulaire";
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); return "redirect:/achat/demandes/" + id; }
    }

    @PostMapping("/{id}")
    public String modifier(@PathVariable Integer id, @ModelAttribute("formulaire") DemandeAchatForm form,
            HttpSession session, Model model, RedirectAttributes ra) {
        try {
            service.modifier(id, utilisateurAchat(session).getId(), form);
            ra.addFlashAttribute("succes", "Brouillon mis à jour."); return "redirect:/achat/demandes/" + id;
        } catch (RuntimeException e) {
            model.addAttribute("erreur", message(e)); model.addAttribute("demandeId", id); preparerFormulaire(model, form);
            return "achat/demandes/formulaire";
        }
    }

    @PostMapping("/{id}/validation-hierarchique")
    public String validerHmp(@PathVariable Integer id, HttpSession session, RedirectAttributes ra) {
        try { service.validerHmp(id, utilisateurAchat(session).getId()); ra.addFlashAttribute("succes", "Validation hiérarchique enregistrée. Le demandeur peut maintenant soumettre la DA."); }
        catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/demandes/" + id;
    }

    @PostMapping("/{id}/soumettre")
    public String soumettre(@PathVariable Integer id, HttpSession session, RedirectAttributes ra) {
        try { service.soumettre(id, utilisateurAchat(session).getId()); ra.addFlashAttribute("succes", "La DA a été soumise au service achat."); }
        catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/demandes/" + id;
    }

    private void preparerFormulaire(Model model, DemandeAchatForm form) {
        model.addAttribute("formulaire", form); model.addAttribute("types", typeRepo.findAll());
        model.addAttribute("departements", departementRepo.findAll()); model.addAttribute("centres", centreRepo.findAll());
        model.addAttribute("articles", articleRepo.findAll().stream().filter(a -> Boolean.TRUE.equals(a.getActif()))
                .sorted(Comparator.comparing(a -> a.getDesignation(), Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))).toList());
    }
    private DemandeAchatForm versFormulaire(DemandeAchat da) {
        DemandeAchatForm f = new DemandeAchatForm(); f.setTypeDemandeId(da.getTypeDemande().getId()); f.setDepartementId(da.getDepartement().getId());
        f.setCentreCoutId(da.getCentreCout().getId()); f.setJustification(da.getJustification()); f.setDateSouhaitee(da.getDateSouhaitee());
        da.getLignes().forEach(l -> { DemandeAchatForm.Ligne ligne = new DemandeAchatForm.Ligne(); ligne.setArticleId(l.getArticle().getId()); ligne.setQuantite(l.getQuantite()); ligne.setCommentaire(l.getCommentaire()); f.getLignes().add(ligne); });
        return f;
    }
    private SessionUser utilisateurAchat(HttpSession session) {
        Object value = session.getAttribute("user");
        if (value instanceof SessionUser user && ("DEMANDEUR".equals(user.getType()) || "ACHETEUR".equals(user.getType()) || "DIRECTEUR".equals(user.getType()))) return user;
        throw new SecurityException("Accès réservé aux utilisateurs du module Achat.");
    }
    private String message(RuntimeException e) { return e.getMessage() == null ? "Une erreur est survenue." : e.getMessage(); }
}
