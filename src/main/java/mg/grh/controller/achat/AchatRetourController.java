package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.RetourForm;
import mg.grh.model.achat.BonRetour;
import mg.grh.model.achat.BrLigne;
import mg.grh.model.achat.Reclamation;
import mg.grh.model.achat.ref.MotifRetour;
import mg.grh.service.achat.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Étape 12 : bon de retour fournisseur (autorisé par le Directeur Achat, sortie physique par le Magasinier). */
@Controller
@RequestMapping("/achat/retours")
public class AchatRetourController {

    private final AchatAcces acces;
    private final RetourAchatService service;
    private final ReclamationAchatService reclamations;
    private final QuantitesAchatService quantites;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;

    public AchatRetourController(AchatAcces acces, RetourAchatService service, ReclamationAchatService reclamations,
            QuantitesAchatService quantites, ReferenceAchatService refs, JournalAchatService journal) {
        this.acces = acces; this.service = service; this.reclamations = reclamations; this.quantites = quantites; this.refs = refs; this.journal = journal;
    }

    @GetMapping
    public String liste(HttpSession session, Model model) {
        acces.suivi(session);
        model.addAttribute("retours", service.retours());
        return "achat/retours/liste";
    }

    @GetMapping("/nouveau")
    public String nouveau(@RequestParam(required = false) Long reclamationId, @RequestParam(required = false) Long brLigneId,
            HttpSession session, Model model) {
        acces.achatOuMagasin(session);
        RetourForm f = new RetourForm();
        BrLigne ligne;
        Reclamation r = null;
        if (reclamationId != null) {
            r = reclamations.reclamation(reclamationId);
            ligne = r.getBrLigne();
            f.setReclamationId(reclamationId);
            f.setQuantite(r.getQuantite());
            String motif = RetourAchatService.motifPourReclamation(r);
            refs.liste(MotifRetour.class).stream().filter(m -> m.est(motif)).findFirst().ifPresent(m -> f.setMotifId(m.getId()));
        } else if (brLigneId != null) {
            ligne = reclamations.brLigne(brLigneId);
            f.setQuantite(quantites.stockQuarantaine(ligne.getArticle().getId()).min(ligne.getQuantiteQuarantaine()));
        } else throw new IllegalArgumentException("Indiquez la réclamation ou la ligne de réception concernée.");
        f.setBrLigneId(ligne.getId());
        model.addAttribute("ligne", ligne);
        model.addAttribute("reclamation", r);
        model.addAttribute("quarantaine", quantites.stockQuarantaine(ligne.getArticle().getId()));
        model.addAttribute("formulaire", f);
        model.addAttribute("motifs", refs.liste(MotifRetour.class));
        return "achat/retours/formulaire";
    }

    @PostMapping
    public String creer(@ModelAttribute RetourForm formulaire, HttpSession session, RedirectAttributes ra) {
        BonRetour r = service.creer(formulaire, acces.achatOuMagasin(session).getId());
        ra.addFlashAttribute("succes", "Bon de retour " + r.getNumero() + " préparé. Le Directeur Achat doit l'autoriser.");
        return "redirect:/achat/retours/" + r.getId();
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model) {
        acces.suivi(session);
        model.addAttribute("retour", service.retour(id));
        model.addAttribute("historique", journal.historique(RetourAchatService.ENTITE, id));
        return "achat/retours/detail";
    }

    @PostMapping("/{id}/valider")
    public String valider(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        service.valider(id, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "Retour autorisé : le magasinier peut effectuer la sortie physique.");
        return "redirect:/achat/retours/" + id;
    }

    @PostMapping("/{id}/remettre")
    public String remettre(@PathVariable Long id, @RequestParam(required = false) String preuve, HttpSession session, RedirectAttributes ra) {
        service.remettre(id, preuve, acces.magasinier(session).getId());
        ra.addFlashAttribute("succes", "Remise au fournisseur enregistrée : sortie de stock effectuée.");
        return "redirect:/achat/retours/" + id;
    }

    @PostMapping("/{id}/annuler")
    public String annuler(@PathVariable Long id, @RequestParam(required = false) String motif, HttpSession session, RedirectAttributes ra) {
        service.annuler(id, motif, acces.achatOuMagasin(session).getId());
        ra.addFlashAttribute("succes", "Bon de retour annulé.");
        return "redirect:/achat/retours/" + id;
    }
}
