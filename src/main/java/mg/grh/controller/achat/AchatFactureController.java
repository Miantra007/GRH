package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.AvoirForm;
import mg.grh.dto.achat.FactureForm;
import mg.grh.model.achat.BonCommande;
import mg.grh.model.achat.BonReception;
import mg.grh.model.achat.FactureFournisseur;
import mg.grh.model.achat.Reclamation;
import mg.grh.service.achat.*;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** Étape 13 : facture fournisseur (document original), rapprochement BC + BR + facture + avoirs. */
@Controller
@RequestMapping("/achat/factures")
public class AchatFactureController {

    private final AchatAcces acces;
    private final FactureAchatService service;
    private final ReclamationAchatService reclamations;
    private final ReceptionAchatService receptions;
    private final FichierAchatService fichiers;
    private final JournalAchatService journal;

    public AchatFactureController(AchatAcces acces, FactureAchatService service, ReclamationAchatService reclamations, ReceptionAchatService receptions,
            FichierAchatService fichiers, JournalAchatService journal) {
        this.acces = acces; this.service = service; this.reclamations = reclamations; this.receptions = receptions; this.fichiers = fichiers; this.journal = journal;
    }

    @GetMapping
    public String liste(HttpSession session, Model model) {
        AchatProfil p = acces.suivi(session);
        List<FactureFournisseur> factures = service.factures();
        model.addAttribute("factures", factures);
        model.addAttribute("situations", factures.stream().collect(java.util.stream.Collectors.toMap(FactureFournisseur::getId, service::situation)));
        model.addAttribute("commandes", p.isFinance() ? service.commandesFacturables() : List.of());
        return "achat/factures/liste";
    }

    @GetMapping("/nouvelle")
    public String nouvelle(@RequestParam Long bcId, HttpSession session, Model model) {
        acces.finance(session);
        BonCommande bc = service.commande(bcId);
        Map<Long, BigDecimal> facturables = service.facturables(bc);
        FactureForm f = new FactureForm();
        f.setBcId(bcId);
        if (bc.getDelaiPaiementJours() != null) f.setDateEcheance(f.getDateFacture().plusDays(bc.getDelaiPaiementJours()));
        bc.getLignes().forEach(l -> {
            FactureForm.Ligne x = new FactureForm.Ligne();
            x.setBcLigneId(l.getId());
            x.setQuantiteFacturee(facturables.get(l.getId()));
            x.setPrixUnitaire(l.getPrixUnitaire());
            x.setTauxTva(l.getTauxTva());
            f.getLignes().add(x);
        });
        model.addAttribute("bc", bc);
        model.addAttribute("facturables", facturables);
        model.addAttribute("receptions", receptionsValidees(bcId));
        model.addAttribute("formulaire", f);
        return "achat/factures/formulaire";
    }

    @PostMapping
    public String enregistrer(@ModelAttribute FactureForm formulaire, @RequestParam(name = "pdf", required = false) MultipartFile pdf,
            HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.finance(session);
        String chemin = fichiers.enregistrerPdf(pdf, "factures", "Facture originale du fournisseur");
        FactureFournisseur f = service.enregistrer(formulaire, chemin, p.getId());
        ra.addFlashAttribute(f.estStatut("CONFORME") ? "succes" : "erreur", "Facture " + f.getNumeroInterne() + " enregistrée — "
                + (f.estStatut("CONFORME") ? "rapprochement conforme, elle peut être payée." : "BLOQUÉE : " + f.getMotifBlocage()));
        return "redirect:/achat/factures/" + f.getId();
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model) {
        AchatProfil p = acces.suivi(session);
        FactureFournisseur f = service.facture(id);
        List<Reclamation> recl = reclamations.toutes().stream()
                .filter(r -> r.getBcLigne().getBonCommande().getId().equals(f.getBonCommande().getId()) && !r.estStatut("ANNULEE")).toList();
        model.addAttribute("facture", f);
        model.addAttribute("rapprochement", service.rapprochement(f));
        model.addAttribute("situation", service.situation(f));
        model.addAttribute("payable", service.payable(f));
        model.addAttribute("avoirs", service.avoirs(id));
        model.addAttribute("paiements", service.paiements(id));
        model.addAttribute("reclamations", recl);
        model.addAttribute("receptions", receptionsValidees(f.getBonCommande().getId()));
        model.addAttribute("avoirForm", new AvoirForm());
        model.addAttribute("historique", journal.historique(FactureAchatService.ENTITE, id));
        model.addAttribute("estFinance", p.isFinance());
        return "achat/factures/detail";
    }

    /**
     * Le schéma relie la facture au BC (et à ses lignes), pas à un BR : la facture est rapprochée du cumul de
     * TOUS les BR validés du BC (ex. BR 1 = 7 chaises, BR 2 = 2 chaises pour un BC de 9).
     */
    private List<BonReception> receptionsValidees(Long bcId) {
        return receptions.receptionsDe(bcId).stream().filter(br -> br.estStatut("VALIDE")).toList();
    }

    @PostMapping("/{id}/controle")
    public String controler(@PathVariable Long id, HttpSession session, RedirectAttributes ra) {
        service.controler(id, acces.finance(session).getId());
        FactureFournisseur f = service.facture(id);
        ra.addFlashAttribute(f.estStatut("CONFORME") ? "succes" : "erreur", f.estStatut("CONFORME")
                ? "Rapprochement conforme : la facture peut être payée." : "Facture toujours bloquée : " + f.getMotifBlocage());
        return "redirect:/achat/factures/" + id;
    }

    @PostMapping("/{id}/exception")
    public String exception(@PathVariable Long id, @RequestParam(required = false) String motif, HttpSession session, RedirectAttributes ra) {
        service.exception(id, motif, acces.finance(session).getId());
        ra.addFlashAttribute("succes", "Facture acceptée en exception (motif tracé).");
        return "redirect:/achat/factures/" + id;
    }

    @PostMapping("/{id}/annuler")
    public String annuler(@PathVariable Long id, @RequestParam(required = false) String motif, HttpSession session, RedirectAttributes ra) {
        service.annuler(id, motif, acces.finance(session).getId());
        ra.addFlashAttribute("succes", "Facture annulée.");
        return "redirect:/achat/factures/" + id;
    }

    @PostMapping("/{id}/avoirs")
    public String avoir(@PathVariable Long id, @ModelAttribute AvoirForm avoirForm, @RequestParam(name = "pdf", required = false) MultipartFile pdf,
            HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.finance(session);
        String chemin = fichiers.enregistrerPdf(pdf, "avoirs", "Avoir original du fournisseur");
        service.enregistrerAvoir(id, avoirForm, chemin, p.getId());
        ra.addFlashAttribute("succes", "Avoir enregistré : il est déduit du montant dû.");
        return "redirect:/achat/factures/" + id;
    }

    @GetMapping("/{id}/pdf")
    public ResponseEntity<Resource> pdf(@PathVariable Long id, HttpSession session) {
        AchatProfil p = acces.profil(session);
        FactureFournisseur f = service.facture(id);
        if (!p.isSuiviGlobal() && !(p.isFournisseur() && f.getFournisseur().getId().equals(p.getId()))) throw new SecurityException("Accès refusé.");
        return AchatFormat.document(fichiers.chemin(f.getFichierPdf()), "application/pdf", "facture-" + f.getNumeroInterne() + ".pdf");
    }

    @GetMapping("/{id}/avoirs/{avoirId}/pdf")
    public ResponseEntity<Resource> avoirPdf(@PathVariable Long id, @PathVariable Long avoirId, HttpSession session) {
        acces.suivi(session);
        Map<String, Object> a = service.avoirs(id).stream().filter(x -> ((Number) x.get("id_avoir")).longValue() == avoirId).findFirst()
                .orElseThrow(() -> new IllegalStateException("Avoir introuvable."));
        return AchatFormat.document(fichiers.chemin((String) a.get("fichier_pdf")), "application/pdf", "avoir-" + avoirId + ".pdf");
    }
}
