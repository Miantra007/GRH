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
        model.addAttribute("aValider", service.aValiderParDirecteur(user.getId()));
        // Le directeur ne saisit pas de DA : son rôle est de valider celles de son département.
        model.addAttribute("peutCreer", estEmetteur(user));
        return "achat/demandes/liste";
    }

    @GetMapping("/nouvelle")
    public String nouvelle(HttpSession session, Model model) {
        emetteur(session);
        DemandeAchatForm form = new DemandeAchatForm(); form.getLignes().add(new DemandeAchatForm.Ligne());
        preparerFormulaire(model, form);
        return "achat/demandes/formulaire";
    }

    @PostMapping
    public String creer(@ModelAttribute("formulaire") DemandeAchatForm form, HttpSession session, Model model, RedirectAttributes ra) {
        try {
            DemandeAchat da = service.creer(emetteur(session).getId(), form);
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
        boolean directeur = da.getDepartement().estDirige(user.getId());
        model.addAttribute("demande", da);
        model.addAttribute("peutModifier", createur && da.estBrouillon() && !da.estValideeParDirecteur());
        model.addAttribute("peutSoumettre", createur && da.estBrouillon() && da.estValideeParDirecteur());
        model.addAttribute("attenteDirecteur", createur && da.estBrouillon() && !da.estValideeParDirecteur());
        model.addAttribute("peutValiderDirecteur", directeur && da.estBrouillon() && !da.estValideeParDirecteur() && !createur);
        return "achat/demandes/detail";
    }

    @GetMapping("/{id}/modifier")
    public String modifierFormulaire(@PathVariable Integer id, HttpSession session, Model model, RedirectAttributes ra) {
        try {
            SessionUser user = utilisateurAchat(session);
            DemandeAchat da = service.trouverAccessible(id, user.getId());
            if (!da.getCreateur().getId().equals(user.getId()) || !da.estBrouillon() || da.estValideeParDirecteur()) throw new SecurityException("Cette DA ne peut plus être modifiée.");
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

    @PostMapping("/{id}/validation-directeur")
    public String validerParDirecteur(@PathVariable Integer id, HttpSession session, RedirectAttributes ra) {
        try { service.validerParDirecteur(id, utilisateurAchat(session).getId()); ra.addFlashAttribute("succes", "Validation du directeur enregistrée. Le demandeur peut maintenant soumettre la DA."); }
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
        // Seuls les départements ayant un directeur peuvent recevoir une DA : sans directeur,
        // personne ne pourrait la valider (elle resterait invisible côté validation).
        model.addAttribute("departements", departementRepo.findAll().stream()
                .filter(d -> d.getDirecteur() != null).toList());
        model.addAttribute("centres", centreRepo.findAll());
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
    /** La saisie d'une DA est réservée à l'émetteur (demandeur / acheteur). Le directeur, lui, valide. */
    private SessionUser emetteur(HttpSession session) {
        SessionUser user = utilisateurAchat(session);
        if (!estEmetteur(user)) throw new SecurityException("Le directeur ne saisit pas de demande d'achat : il valide celles de son département.");
        return user;
    }
    private boolean estEmetteur(SessionUser user) {
        return "DEMANDEUR".equals(user.getType()) || "ACHETEUR".equals(user.getType());
    }
    private String message(RuntimeException e) { return e.getMessage() == null ? "Une erreur est survenue." : e.getMessage(); }
}
