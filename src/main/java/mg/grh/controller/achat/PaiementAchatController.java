package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.AffectationPaiementForm;
import mg.grh.dto.achat.PaiementForm;
import mg.grh.service.achat.FichierAchatService;
import mg.grh.service.achat.PaiementAchatService;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.file.Files;
import java.util.List;
import java.util.Map;

/**
 * Étape 14 : paiement des factures fournisseur (Financier).
 * Reprend le contrôleur existant ; corrections : identité et rôle via AchatAcces (session), justificatif stocké par
 * FichierAchatService (contrôle du type réel, anti-traversée), suppression du fichier si l'enregistrement échoue,
 * identifiants Long alignés sur le schéma (BIGSERIAL).
 */
@Controller
@RequestMapping("/achat/paiements")
public class PaiementAchatController {

    private final AchatAcces acces;
    private final PaiementAchatService service;
    private final FichierAchatService fichiers;

    public PaiementAchatController(AchatAcces acces, PaiementAchatService service, FichierAchatService fichiers) {
        this.acces = acces; this.service = service; this.fichiers = fichiers;
    }

    @GetMapping
    public String liste(Model model, HttpSession session) {
        AchatProfil p = acces.suivi(session);
        List<Map<String, Object>> factures = service.facturesAPayer();
        PaiementForm formulaire = new PaiementForm();
        for (Map<String, Object> facture : factures) {
            AffectationPaiementForm affectation = new AffectationPaiementForm();
            affectation.setIdFacture(((Number) facture.get("id_facture")).longValue());
            formulaire.getAffectations().add(affectation);
        }
        model.addAttribute("factures", factures);
        model.addAttribute("bloquees", service.facturesBloquees());
        model.addAttribute("modes", service.modesPaiement());
        model.addAttribute("historique", service.historique());
        model.addAttribute("formulaire", formulaire);
        model.addAttribute("estFinance", p.isFinance());
        return "achat/paiements";
    }

    @PostMapping
    public String enregistrer(@ModelAttribute("formulaire") PaiementForm formulaire,
            @RequestParam(name = "justificatif", required = false) MultipartFile justificatif, HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.finance(session);
        if (justificatif == null || justificatif.isEmpty()) throw new IllegalArgumentException("Joignez le justificatif du paiement (PDF, JPEG ou PNG, 10 Mo maximum).");
        String chemin = fichiers.enregistrerFacultatif(justificatif, "paiements", "Justificatif de paiement");
        try {
            String numero = service.enregistrer(formulaire, p.getId(), chemin);
            ra.addFlashAttribute("succes", "Paiement " + numero + " enregistré et affecté aux factures sélectionnées.");
        } catch (RuntimeException e) {
            try { Files.deleteIfExists(fichiers.chemin(chemin)); } catch (Exception ignored) { }
            throw e;
        }
        return "redirect:/achat/paiements";
    }

    @GetMapping("/{id}/justificatif")
    public ResponseEntity<Resource> justificatif(@PathVariable Long id, HttpSession session) {
        acces.finance(session);
        String chemin = service.justificatif(id);
        return AchatFormat.document(fichiers.chemin(chemin), fichiers.typeMime(chemin), "paiement-" + id + "-justificatif");
    }
}
