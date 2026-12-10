package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.ProformaForm;
import mg.grh.model.achat.BonCommande;
import mg.grh.model.achat.DaLigne;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.model.achat.Fournisseur;
import mg.grh.model.achat.Proforma;
import mg.grh.service.achat.BonCommandeService;
import mg.grh.service.achat.ConsultationFournisseurService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Espace du fournisseur connecté (rôle « Fournisseur »).
 *
 * Module 2 : il dépose lui-même son pro-forma sur les consultations ouvertes, au lieu que
 * l'acheteur ressaisisse son devis papier. Il ne voit jamais les offres de ses concurrents :
 * aucune méthode de comparaison n'est exposée ici.
 *
 * Module 4 : il consulte les bons de commande qui lui ont été envoyés, en lecture seule.
 */
@Controller
@RequestMapping("/achat/fournisseur")
public class AchatFournisseurWebController {

    private final ConsultationFournisseurService consultations;
    private final BonCommandeService commandes;

    public AchatFournisseurWebController(ConsultationFournisseurService consultations, BonCommandeService commandes) {
        this.consultations = consultations;
        this.commandes = commandes;
    }

    // ----------------------------------------------------------------- module 2

    @GetMapping("/consultations")
    public String listeConsultations(HttpSession session, Model model) {
        Fournisseur moi = moi(session);
        List<DemandeAchat> ouvertes = consultations.consultationsOuvertesPourFournisseur(compte(session).getId());
        Map<Integer, Proforma> mesOffres = new LinkedHashMap<>();
        for (DemandeAchat da : ouvertes) {
            Proforma offre = consultations.monOffre(da.getId(), moi.getId());
            if (offre != null) mesOffres.put(da.getId(), offre);
        }
        model.addAttribute("fournisseur", moi);
        model.addAttribute("demandes", ouvertes);
        model.addAttribute("mesOffres", mesOffres);
        return "achat/fournisseur/consultations";
    }

    @GetMapping("/consultations/{daId}")
    public String formulaireProforma(@PathVariable Integer daId, HttpSession session, Model model, RedirectAttributes ra) {
        try {
            Fournisseur moi = moi(session);
            DemandeAchat da = consultationOuverte(daId, session);
            Proforma offre = consultations.monOffre(daId, moi.getId());
            List<DaLigne> lignes = consultations.lignesRestantAacheter(da);
            ProformaForm form = new ProformaForm();
            form.setFournisseurId(moi.getId());
            lignes.forEach(l -> {
                ProformaForm.Ligne ligne = new ProformaForm.Ligne();
                ligne.setDaLigneId(l.getId());
                form.getLignes().add(ligne);
            });
            model.addAttribute("fournisseur", moi);
            model.addAttribute("demande", da);
            model.addAttribute("lignesAacheter", lignes);
            model.addAttribute("monOffre", offre);
            model.addAttribute("formulaire", form);
            return "achat/fournisseur/proforma-form";
        } catch (RuntimeException e) {
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/fournisseur/consultations";
        }
    }

    @PostMapping("/consultations/{daId}")
    public String deposerProforma(@PathVariable Integer daId, @ModelAttribute("formulaire") ProformaForm form,
            HttpSession session, Model model, RedirectAttributes ra) {
        try {
            consultations.deposerProformaFournisseur(daId, compte(session).getId(), form);
            ra.addFlashAttribute("succes", "Votre pro-forma a été déposé. Le service achat le comparera aux autres offres.");
            return "redirect:/achat/fournisseur/consultations";
        } catch (RuntimeException e) {
            Fournisseur moi = moi(session);
            DemandeAchat da = consultations.demande(daId);
            model.addAttribute("erreur", message(e));
            model.addAttribute("fournisseur", moi);
            model.addAttribute("demande", da);
            model.addAttribute("lignesAacheter", consultations.lignesRestantAacheter(da));
            model.addAttribute("monOffre", consultations.monOffre(daId, moi.getId()));
            return "achat/fournisseur/proforma-form";
        }
    }

    // ----------------------------------------------------------------- module 4

    @GetMapping("/commandes")
    public String listeCommandes(HttpSession session, Model model) {
        Fournisseur moi = moi(session);
        model.addAttribute("fournisseur", moi);
        model.addAttribute("commandes", commandes.commandesDuFournisseur(moi.getId()));
        return "achat/fournisseur/commandes";
    }

    @GetMapping("/commandes/{id}")
    public String detailCommande(@PathVariable Integer id, HttpSession session, Model model, RedirectAttributes ra) {
        try {
            Fournisseur moi = moi(session);
            BonCommande bc = commandes.commandeDuFournisseur(id, moi.getId());
            model.addAttribute("fournisseur", moi);
            model.addAttribute("commande", bc);
            model.addAttribute("version", commandes.versionCourante(bc.getId()));
            return "achat/fournisseur/commande-detail";
        } catch (RuntimeException e) {
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/fournisseur/commandes";
        }
    }

    // ----------------------------------------------------------------- garde

    private SessionUser compte(HttpSession session) {
        Object value = session.getAttribute("user");
        if (value instanceof SessionUser user && "FOURNISSEUR".equals(user.getType())) return user;
        throw new SecurityException("Accès réservé aux fournisseurs.");
    }

    /** Le fournisseur rattaché au compte connecté. */
    private Fournisseur moi(HttpSession session) {
        return consultations.fournisseurDuCompte(compte(session).getId());
    }

    /** Refuse l'accès à une DA qui n'est pas ouverte à la consultation. */
    private DemandeAchat consultationOuverte(Integer daId, HttpSession session) {
        compte(session);
        DemandeAchat da = consultations.demande(daId);
        if (!consultations.ouverteALaConsultation(da)) {
            throw new SecurityException("Cette demande n'est pas ouverte à la consultation des fournisseurs.");
        }
        List<DemandeAchat> ouvertes = new ArrayList<>(consultations.consultationsOuvertesPourFournisseur(compte(session).getId()));
        if (ouvertes.stream().noneMatch(d -> d.getId().equals(daId))) {
            throw new SecurityException("Cette demande n'est pas ouverte à la consultation des fournisseurs.");
        }
        return da;
    }

    private String message(RuntimeException e) {
        return e.getMessage() == null ? "Une erreur est survenue." : e.getMessage();
    }
}
