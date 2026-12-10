package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.ReclamationForm;
import mg.grh.model.Departement;
import mg.grh.model.achat.BrLigne;
import mg.grh.model.achat.Reclamation;
import mg.grh.model.achat.ReclamationPiece;
import mg.grh.model.achat.ref.SolutionDemandee;
import mg.grh.model.achat.ref.TypeReclamation;
import mg.grh.service.achat.*;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Étape 11 : réclamation après réception (défaut découvert plus tard). */
@Controller
@RequestMapping("/achat/reclamations")
public class AchatReclamationController {

    private final AchatAcces acces;
    private final ReclamationAchatService service;
    private final ReferenceAchatService refs;
    private final FichierAchatService fichiers;
    private final JournalAchatService journal;

    public AchatReclamationController(AchatAcces acces, ReclamationAchatService service, ReferenceAchatService refs,
            FichierAchatService fichiers, JournalAchatService journal) {
        this.acces = acces; this.service = service; this.refs = refs; this.fichiers = fichiers; this.journal = journal;
    }

    @GetMapping
    public String liste(HttpSession session, Model model) {
        AchatProfil p = acces.interne(session);
        model.addAttribute("reclamations", p.isSuiviGlobal() ? service.toutes() : service.desDepartements(departements(p)));
        return "achat/reclamations/liste";
    }

    @GetMapping("/nouvelle")
    public String nouvelle(@RequestParam Long brLigneId, HttpSession session, Model model) {
        AchatProfil p = acces.interne(session);
        BrLigne l = service.brLigne(brLigneId);
        verifierCreation(p, l);
        ReclamationForm f = new ReclamationForm();
        f.setBrLigneId(brLigneId);
        f.setQuantite(service.reclamable(l));
        model.addAttribute("ligne", l);
        model.addAttribute("reclamable", service.reclamable(l));
        model.addAttribute("formulaire", f);
        model.addAttribute("types", refs.liste(TypeReclamation.class));
        model.addAttribute("solutions", refs.liste(SolutionDemandee.class));
        return "achat/reclamations/formulaire";
    }

    @PostMapping
    public String creer(@ModelAttribute ReclamationForm formulaire, @RequestParam(name = "pieces", required = false) List<MultipartFile> pieces,
            HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.interne(session);
        verifierCreation(p, service.brLigne(formulaire.getBrLigneId()));
        List<String[]> fichiersJoints = new ArrayList<>();
        if (pieces != null) for (MultipartFile m : pieces) {
            String chemin = fichiers.enregistrerFacultatif(m, "reclamations", "Pièce jointe");
            if (chemin != null) fichiersJoints.add(new String[]{chemin, m.getOriginalFilename(), fichiers.typeMime(chemin)});
        }
        Reclamation r = service.creer(formulaire, fichiersJoints, p.getId());
        ra.addFlashAttribute("succes", "Réclamation " + r.getNumero() + " enregistrée : les articles concernés sont en quarantaine. "
                + "Le Directeur Achat la vérifie puis l'envoie au fournisseur.");
        return "redirect:/achat/reclamations/" + r.getId();
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model) {
        AchatProfil p = acces.interne(session);
        Reclamation r = verifierLecture(p, service.reclamation(id));
        model.addAttribute("reclamation", r);
        model.addAttribute("historique", journal.historique(ReclamationAchatService.ENTITE, id));
        model.addAttribute("motifRetour", RetourAchatService.motifPourReclamation(r));
        return "achat/reclamations/detail";
    }

    @PostMapping("/{id}/envoyer")
    public String envoyer(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        service.envoyer(id, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "Réclamation envoyée au fournisseur.");
        return "redirect:/achat/reclamations/" + id;
    }

    @PostMapping("/{id}/annuler")
    public String annuler(@PathVariable Long id, @RequestParam(required = false) String motif, HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.interne(session);
        Reclamation r = service.reclamation(id);
        if (!p.isDirecteurAchat() && !r.getCreateur().getId().equals(p.getId())) throw new SecurityException("Seul le créateur ou le Directeur Achat annule une réclamation.");
        service.annuler(id, motif, p.getId());
        ra.addFlashAttribute("succes", "Réclamation annulée : les articles sortent de quarantaine.");
        return "redirect:/achat/reclamations/" + id;
    }

    @PostMapping("/{id}/reponse")
    public String traiterReponse(@PathVariable Long id, @RequestParam boolean accepter, @RequestParam(required = false) String commentaire,
            HttpSession session, RedirectAttributes ra) {
        service.traiterReponse(id, accepter, commentaire, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", accepter ? "Proposition du fournisseur acceptée." : "Proposition contestée : le fournisseur doit répondre à nouveau.");
        return "redirect:/achat/reclamations/" + id;
    }

    @PostMapping("/{id}/resoudre")
    public String resoudre(@PathVariable Long id, @RequestParam(required = false) String commentaire, HttpSession session, RedirectAttributes ra) {
        service.resoudre(id, commentaire, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "Réclamation clôturée (résolue).");
        return "redirect:/achat/reclamations/" + id;
    }

    @GetMapping("/{id}/pieces/{pieceId}")
    public ResponseEntity<Resource> piece(@PathVariable Long id, @PathVariable Long pieceId, HttpSession session) {
        AchatProfil p = acces.profil(session);
        Reclamation r = service.reclamation(id);
        if (p.isFournisseur()) {
            if (!r.getFournisseur().getId().equals(p.getId()) || r.getDateEnvoi() == null) throw new SecurityException("Accès refusé.");
        } else verifierLecture(p, r);
        ReclamationPiece piece = r.getPieces().stream().filter(x -> x.getId().equals(pieceId)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Pièce introuvable."));
        return AchatFormat.document(fichiers.chemin(piece.getCheminFichier()), piece.getTypeMime() == null
                ? fichiers.typeMime(piece.getCheminFichier()) : piece.getTypeMime(), piece.getNomFichier() == null ? "piece" : piece.getNomFichier());
    }

    /** Créateurs possibles : service achat, magasin, ou service demandeur (Manager / Directeur du département de la DA). */
    private void verifierCreation(AchatProfil p, BrLigne l) {
        Departement d = l.getBcLigne().getBonCommande().getDemande().getDepartement();
        if (!(p.isDirecteurAchat() || p.isMagasinier() || d.estGerePar(p.getId()) || d.estDirige(p.getId())))
            throw new SecurityException("Seuls le service demandeur, le magasin ou le Directeur Achat créent une réclamation sur cette réception.");
    }

    private Reclamation verifierLecture(AchatProfil p, Reclamation r) {
        if (p.isSuiviGlobal()) return r;
        Departement d = r.getBcLigne().getBonCommande().getDemande().getDepartement();
        if (d.estGerePar(p.getId()) || d.estDirige(p.getId())) return r;
        throw new SecurityException("Accès refusé à cette réclamation.");
    }

    private Set<Integer> departements(AchatProfil p) {
        Set<Integer> ids = new HashSet<>();
        acces.departementsGeres(p.getId()).forEach(d -> ids.add(d.getId()));
        acces.departementsDiriges(p.getId()).forEach(d -> ids.add(d.getId()));
        return ids;
    }
}
