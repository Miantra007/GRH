package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.DemandeAchatForm;
import mg.grh.model.Departement;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.model.achat.ref.PrioriteDa;
import mg.grh.repository.achat.ArticleRepository;
import mg.grh.repository.achat.CentreCoutRepository;
import mg.grh.service.achat.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;

/** Étapes 1 et 2 : demandes d'achat (création par le Manager, validation par le directeur du département). */
@Controller
@RequestMapping("/achat/demandes")
public class AchatDemandeController {

    private final AchatAcces acces;
    private final DemandeAchatService service;
    private final StockAchatService stock;
    private final ConsultationAchatService consultations;
    private final BonCommandeService commandes;
    private final ReceptionAchatService receptions;
    private final QuantitesAchatService quantites;
    private final ArticleRepository articles;
    private final CentreCoutRepository centres;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;

    public AchatDemandeController(AchatAcces acces, DemandeAchatService service, StockAchatService stock,
            ConsultationAchatService consultations, BonCommandeService commandes, ReceptionAchatService receptions,
            QuantitesAchatService quantites, ArticleRepository articles, CentreCoutRepository centres, ReferenceAchatService refs,
            JournalAchatService journal) {
        this.acces = acces; this.service = service; this.stock = stock; this.consultations = consultations; this.commandes = commandes;
        this.receptions = receptions;
        this.quantites = quantites; this.articles = articles; this.centres = centres; this.refs = refs; this.journal = journal;
    }

    @GetMapping
    public String liste(HttpSession session, Model model) {
        AchatProfil p = acces.interne(session);
        model.addAttribute("mesDemandes", service.mesDemandes(p.getId()));
        model.addAttribute("demandesDirigees", p.isDirecteurDepartement() ? service.demandesDirigees(p.getId()) : List.of());
        model.addAttribute("toutes", p.isSuiviGlobal() ? service.demandesTransmises() : List.of());
        return "achat/demandes/liste";
    }

    @GetMapping("/a-valider")
    public String aValider(HttpSession session, Model model) {
        AchatProfil p = acces.interne(session);
        model.addAttribute("demandes", service.aValider(p.getId(), p.isDg()));
        return "achat/demandes/a-valider";
    }

    @GetMapping("/nouvelle")
    public String nouvelle(HttpSession session, Model model) {
        AchatProfil p = acces.interne(session);
        List<Departement> depts = service.departementsGeres(p.getId());
        if (depts.isEmpty()) throw new SecurityException("Seul le responsable (Manager) d'un département crée des demandes d'achat.");
        DemandeAchatForm f = new DemandeAchatForm();
        f.setDepartementId(depts.get(0).getId());
        f.setPrioriteId(refs.ref(PrioriteDa.class, "NORMALE").getId());
        f.getLignes().add(new DemandeAchatForm.Ligne());
        preparer(model, f, p, null);
        return "achat/demandes/formulaire";
    }

    @PostMapping
    public String creer(@ModelAttribute("formulaire") DemandeAchatForm form, @RequestParam(defaultValue = "brouillon") String action,
            HttpSession session, Model model, RedirectAttributes ra) {
        AchatProfil p = acces.interne(session);
        try {
            DemandeAchat da = service.creer(p.getId(), form, "soumettre".equals(action));
            ra.addFlashAttribute("succes", "soumettre".equals(action) ? "DA " + da.getNumero() + " soumise au directeur du département."
                    : "DA " + da.getNumero() + " enregistrée en brouillon.");
            return "redirect:/achat/demandes/" + da.getId();
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            model.addAttribute("erreur", e.getMessage());
            preparer(model, form, p, null);
            return "achat/demandes/formulaire";
        }
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model) {
        AchatProfil p = acces.interne(session);
        DemandeAchat da = service.demande(id);
        boolean createur = da.getCreateur().getId().equals(p.getId());
        boolean voit = createur || da.getDepartement().estDirige(p.getId()) || da.getDepartement().estGerePar(p.getId())
                || (p.isSuiviGlobal() && !da.estStatut("BROUILLON")) || (p.isDg() && service.validationDelegueeDg(da));
        if (!voit) throw new SecurityException("Vous n'avez pas accès à cette demande d'achat.");
        model.addAttribute("demande", da);
        model.addAttribute("createur", createur);
        model.addAttribute("peutModifier", createur && da.estModifiable());
        model.addAttribute("peutAnnuler", createur && (da.estModifiable() || da.estStatut("SOUMISE")));
        model.addAttribute("peutValider", service.peutValider(da, p.getId(), p.isDg()));
        model.addAttribute("validateur", service.validateurAttendu(da));
        model.addAttribute("validations", service.validations(id));
        model.addAttribute("budget", service.budget(da));
        model.addAttribute("historique", journal.historiqueDossier(id));
        model.addAttribute("consultations", consultations.consultationsDe(id));
        var bcs = commandes.commandesDe(id);
        model.addAttribute("commandes", bcs);
        // Bons de réception validés : le département y signale les articles défectueux (réclamation).
        model.addAttribute("receptions", bcs.stream().flatMap(b -> receptions.receptionsDe(b.getId()).stream())
                .filter(br -> br.estStatut("VALIDE")).toList());
        model.addAttribute("q", quantites);
        return "achat/demandes/detail";
    }

    @GetMapping("/{id}/modifier")
    public String modifierFormulaire(@PathVariable Long id, HttpSession session, Model model) {
        AchatProfil p = acces.interne(session);
        DemandeAchat da = service.demande(id);
        if (!da.getCreateur().getId().equals(p.getId()) || !da.estModifiable()) throw new SecurityException("Cette DA ne peut plus être modifiée.");
        DemandeAchatForm f = new DemandeAchatForm();
        f.setDepartementId(da.getDepartement().getId());
        f.setCentreCoutId(da.getCentreCout() == null ? null : da.getCentreCout().getId());
        f.setPrioriteId(da.getPriorite().getId());
        f.setJustification(da.getJustification());
        f.setDateSouhaitee(da.getDateSouhaitee());
        da.getLignes().forEach(l -> {
            DemandeAchatForm.Ligne ligne = new DemandeAchatForm.Ligne();
            ligne.setArticleId(l.getArticle().getId());
            ligne.setQuantite(l.getQuantiteDemandee());
            ligne.setSpecification(l.getSpecification());
            f.getLignes().add(ligne);
        });
        preparer(model, f, p, da);
        return "achat/demandes/formulaire";
    }

    @PostMapping("/{id}")
    public String modifier(@PathVariable Long id, @ModelAttribute("formulaire") DemandeAchatForm form,
            @RequestParam(defaultValue = "brouillon") String action, HttpSession session, Model model, RedirectAttributes ra) {
        AchatProfil p = acces.interne(session);
        try {
            service.modifier(id, p.getId(), form, "soumettre".equals(action));
            ra.addFlashAttribute("succes", "soumettre".equals(action) ? "DA soumise au directeur du département." : "Brouillon enregistré.");
            return "redirect:/achat/demandes/" + id;
        } catch (IllegalArgumentException | IllegalStateException | SecurityException e) {
            model.addAttribute("erreur", e.getMessage());
            preparer(model, form, p, service.demande(id));
            return "achat/demandes/formulaire";
        }
    }

    @PostMapping("/{id}/soumettre")
    public String soumettre(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        service.soumettre(id, acces.interne(session).getId());
        ra.addFlashAttribute("succes", "DA soumise au validateur.");
        return "redirect:/achat/demandes/" + id;
    }

    @PostMapping("/{id}/annuler")
    public String annuler(@PathVariable Long id, @RequestParam(required = false) String motif, HttpSession session, RedirectAttributes ra) {
        service.annuler(id, acces.interne(session).getId(), motif);
        ra.addFlashAttribute("succes", "DA annulée.");
        return "redirect:/achat/demandes/" + id;
    }

    @PostMapping("/{id}/decision")
    public String decider(@PathVariable Long id, @RequestParam String decision, @RequestParam(required = false) String commentaire,
            HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.interne(session);
        service.decider(id, p.getId(), p.isDg(), decision, commentaire);
        ra.addFlashAttribute("succes", switch (decision) {
            case "APPROUVEE" -> "DA approuvée : elle est transmise au Directeur Achat.";
            case "REJETEE" -> "DA rejetée.";
            default -> "DA renvoyée au demandeur pour correction.";
        });
        return "redirect:/achat/demandes/" + id;
    }

    @PostMapping("/{id}/cloturer")
    public String cloturer(@PathVariable Long id, @RequestParam(required = false) String motif, HttpSession session, RedirectAttributes ra) {
        stock.cloturer(id, motif, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "DA clôturée.");
        return "redirect:/achat/demandes/" + id;
    }

    private void preparer(Model model, DemandeAchatForm form, AchatProfil p, DemandeAchat da) {
        if (form.getLignes().isEmpty()) form.getLignes().add(new DemandeAchatForm.Ligne());
        List<Departement> depts = service.departementsGeres(p.getId());
        List<Object> lesCentres = new ArrayList<>();
        depts.forEach(d -> lesCentres.addAll(centres.findByDepartementIdOrderByLibelleAsc(d.getId())));
        model.addAttribute("formulaire", form);
        model.addAttribute("demande", da);
        model.addAttribute("departements", depts);
        model.addAttribute("centres", lesCentres);
        model.addAttribute("priorites", refs.liste(PrioriteDa.class));
        model.addAttribute("articles", articles.findByActifTrueOrderByDesignationAsc());
    }
}
