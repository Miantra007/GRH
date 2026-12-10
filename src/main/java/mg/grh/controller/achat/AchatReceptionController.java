package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.LigneReception;
import mg.grh.dto.achat.ReceptionForm;
import mg.grh.model.achat.BonCommande;
import mg.grh.model.achat.BonReception;
import mg.grh.model.achat.Reclamation;
import mg.grh.service.achat.*;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

/** Étapes 8 à 10 : bon de livraison, bon de réception, surplus, reste à livrer (RLA). */
@Controller
@RequestMapping("/achat")
public class AchatReceptionController {

    private final AchatAcces acces;
    private final ReceptionAchatService service;
    private final ReclamationAchatService reclamations;
    private final FichierAchatService fichiers;
    private final JournalAchatService journal;

    public AchatReceptionController(AchatAcces acces, ReceptionAchatService service, ReclamationAchatService reclamations,
            FichierAchatService fichiers, JournalAchatService journal) {
        this.acces = acces; this.service = service; this.reclamations = reclamations; this.fichiers = fichiers; this.journal = journal;
    }

    @GetMapping("/receptions")
    public String liste(HttpSession session, Model model) {
        acces.suivi(session);
        model.addAttribute("commandes", service.commandesAReceptionner());
        model.addAttribute("receptions", service.receptions());
        return "achat/receptions/liste";
    }

    @GetMapping("/receptions/commande/{bcId}")
    public String commande(@PathVariable Long bcId, HttpSession session, Model model) {
        AchatProfil p = acces.suivi(session);
        BonCommande bc = service.commande(bcId);
        model.addAttribute("bc", bc);
        model.addAttribute("etat", service.etatLignes(bc));
        model.addAttribute("rla", service.rlaTotal(bc));
        model.addAttribute("receptions", service.receptionsDe(bcId));
        model.addAttribute("remplacements", service.remplacementsAttendus(bcId));
        model.addAttribute("peutReceptionner", p.isMagasinier() && bc.estReceptionnable());
        return "achat/receptions/commande";
    }

    @GetMapping("/receptions/commande/{bcId}/nouveau")
    public String nouveau(@PathVariable Long bcId, @RequestParam(required = false) Long reclamationId, HttpSession session, Model model) {
        acces.magasinier(session);
        BonCommande bc = service.commande(bcId);
        if (!bc.estReceptionnable()) throw new IllegalStateException("Le BC doit être confirmé par le fournisseur avant toute réception.");
        List<LigneReception> etat = service.etatLignes(bc);
        Reclamation remplacement = reclamationId == null ? null : service.remplacementsAttendus(bcId).stream()
                .filter(r -> r.getId().equals(reclamationId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Cette réclamation n'attend pas de remplacement sur ce BC."));
        ReceptionForm f = new ReceptionForm();
        f.setReclamationId(reclamationId);
        etat.forEach(l -> {
            ReceptionForm.Ligne x = new ReceptionForm.Ligne();
            x.setBcLigneId(l.getLigne().getId());
            f.getLignes().add(x);
        });
        model.addAttribute("bc", bc);
        model.addAttribute("etat", etat);
        model.addAttribute("remplacement", remplacement);
        model.addAttribute("formulaire", f);
        return "achat/receptions/nouveau";
    }

    @PostMapping("/receptions/commande/{bcId}")
    public String enregistrer(@PathVariable Long bcId, @ModelAttribute ReceptionForm formulaire,
            @RequestParam(name = "fichierBl", required = false) MultipartFile fichierBl,
            @RequestParam(defaultValue = "false") boolean valider, HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.magasinier(session);
        String chemin = fichiers.enregistrerFacultatif(fichierBl, "bl", "Bon de livraison");
        BonReception br;
        if (valider) {
            br = service.enregistrerEtValider(bcId, formulaire, chemin, p.getId());
            ra.addFlashAttribute("succes", "Bon de réception " + br.getNumero() + " enregistré et validé : stock mis à jour.");
        } else {
            br = service.enregistrer(bcId, formulaire, chemin, p.getId());
            ra.addFlashAttribute("succes", "Bon de réception " + br.getNumero() + " enregistré en brouillon. Validez-le pour mettre à jour le stock.");
        }
        return "redirect:/achat/receptions/" + br.getId();
    }

    @GetMapping("/receptions/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model) {
        AchatProfil p = acces.profil(session);
        BonReception br = service.reception(id);
        boolean demandeur = br.getBonCommande().getDemande().getDepartement().estGerePar(p.getId())
                || br.getBonCommande().getDemande().getDepartement().estDirige(p.getId());
        if (!p.isSuiviGlobal() && !demandeur) throw new SecurityException("Accès refusé à ce bon de réception.");
        model.addAttribute("br", br);
        model.addAttribute("surplus", service.surplusDe(id));
        model.addAttribute("remplacement", service.reclamationRemplacee(id).orElse(null));
        model.addAttribute("reclamations", reclamations);
        model.addAttribute("historique", journal.historique(ReceptionAchatService.ENTITE, id));
        model.addAttribute("peutReclamer", br.estStatut("VALIDE") && (p.isDirecteurAchat() || p.isMagasinier() || demandeur));
        return "achat/receptions/detail";
    }

    @PostMapping("/receptions/{id}/valider")
    public String valider(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        service.valider(id, acces.magasinier(session).getId());
        ra.addFlashAttribute("succes", "Bon de réception validé : quantités acceptées entrées en stock.");
        return "redirect:/achat/receptions/" + id;
    }

    @PostMapping("/receptions/{id}/annuler")
    public String annuler(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        service.annuler(id, acces.magasinier(session).getId());
        ra.addFlashAttribute("succes", "Bon de réception annulé.");
        return "redirect:/achat/receptions/" + id;
    }

    @GetMapping("/receptions/{id}/bl")
    public ResponseEntity<Resource> bl(@PathVariable Long id, HttpSession session) {
        acces.suivi(session);
        BonReception br = service.reception(id);
        if (br.getBonLivraison() == null || br.getBonLivraison().getFichierBl() == null) throw new IllegalStateException("Aucun BL scanné.");
        String f = br.getBonLivraison().getFichierBl();
        return AchatFormat.document(fichiers.chemin(f), fichiers.typeMime(f), "bl-" + br.getBonLivraison().getNumeroBlFournisseur());
    }

    @GetMapping("/surplus")
    public String surplus(HttpSession session, Model model) {
        acces.suivi(session);
        model.addAttribute("enAttente", service.surplusEnAttente());
        model.addAttribute("tous", service.tousLesSurplus());
        return "achat/surplus/liste";
    }

    @PostMapping("/surplus/{id}/decision")
    public String deciderSurplus(@PathVariable Long id, @RequestParam boolean accepter, @RequestParam(required = false) String motif,
            HttpSession session, RedirectAttributes ra) {
        service.deciderSurplus(id, accepter, motif, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", accepter ? "Surplus accepté : les unités entrent en stock disponible."
                : "Surplus refusé : un bon de retour a été préparé pour le magasinier.");
        return "redirect:/achat/surplus";
    }
}
