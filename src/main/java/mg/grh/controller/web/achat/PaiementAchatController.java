package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.AffectationPaiementForm;
import mg.grh.dto.achat.PaiementForm;
import mg.grh.service.achat.PaiementAchatService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;
import java.util.Arrays;

@Controller
@RequestMapping("/achat/paiements")
public class PaiementAchatController {
    private final PaiementAchatService service;
    private final Path justificatifDirectory;

    public PaiementAchatController(PaiementAchatService service,
            @Value("${grh.achat.paiements-dir:uploads/achat/paiements}") String justificatifDirectory) {
        this.service = service;
        this.justificatifDirectory = Path.of(justificatifDirectory).toAbsolutePath().normalize();
    }

    @GetMapping
    public String liste(Model model, HttpSession session) {
        finance(session);
        var factures = service.facturesAPayer();
        PaiementForm formulaire = new PaiementForm();
        for (var facture : factures) {
            AffectationPaiementForm affectation = new AffectationPaiementForm();
            affectation.setIdFacture(((Number) facture.get("id_facture")).intValue());
            formulaire.getAffectations().add(affectation);
        }
        model.addAttribute("factures", factures);
        model.addAttribute("modes", service.modesPaiement());
        model.addAttribute("historique", service.historique());
        model.addAttribute("formulaire", formulaire);
        return "achat/paiements";
    }

    @PostMapping
    public String enregistrer(@ModelAttribute("formulaire") PaiementForm formulaire,
            @RequestParam("justificatif") MultipartFile justificatif, HttpSession session, RedirectAttributes ra) {
        Path saved = null;
        try {
            SessionUser acteur = finance(session);
            if (justificatif == null || justificatif.isEmpty() || justificatif.getSize() > 10 * 1024 * 1024)
                throw new IllegalArgumentException("Joignez le justificatif du paiement (PDF, JPEG ou PNG, 10 Mo maximum).");
            byte[] head = justificatif.getBytes();
            boolean pdf = head.length >= 5 && head[0] == '%' && head[1] == 'P' && head[2] == 'D' && head[3] == 'F' && head[4] == '-';
            boolean png = head.length >= 8 && (head[0] & 255) == 137 && head[1] == 80 && head[2] == 78 && head[3] == 71;
            boolean jpeg = head.length >= 3 && (head[0] & 255) == 255 && (head[1] & 255) == 216 && (head[2] & 255) == 255;
            if (!pdf && !png && !jpeg) throw new IllegalArgumentException("Le justificatif doit être un PDF, JPEG ou PNG valide.");
            Path dir = justificatifDirectory.resolve(acteur.getId().toString()).normalize();
            if (!dir.startsWith(justificatifDirectory)) throw new SecurityException("Chemin de stockage invalide.");
            Files.createDirectories(dir);
            saved = dir.resolve(UUID.randomUUID() + (pdf ? ".pdf" : png ? ".png" : ".jpg"));
            Files.copy(justificatif.getInputStream(), saved, StandardCopyOption.REPLACE_EXISTING);
            String relativePath = justificatifDirectory.relativize(saved).toString().replace('\\', '/');
            service.enregistrer(formulaire, acteur.getId(), relativePath);
            ra.addFlashAttribute("succes", "Paiement enregistré et affecté aux factures sélectionnées.");
        } catch (RuntimeException | IOException e) {
            if (saved != null) try { Files.deleteIfExists(saved); } catch (IOException ignored) { }
            ra.addFlashAttribute("erreur", e.getMessage());
        }
        return "redirect:/achat/paiements";
    }

    @GetMapping("/{id}/justificatif")
    public ResponseEntity<InputStreamResource> telecharger(@PathVariable Integer id, HttpSession session) throws IOException {
        finance(session);
        String path = service.justificatif(id);
        if (path == null || path.isBlank()) throw new IllegalStateException("Aucun justificatif n'est associé à ce paiement.");
        Path fichier = justificatifDirectory.resolve(path).normalize();
        if (!fichier.startsWith(justificatifDirectory) || !Files.isRegularFile(fichier)) throw new IllegalStateException("Le justificatif est introuvable.");
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"paiement-" + id + "-justificatif\"")
                .body(new InputStreamResource(Files.newInputStream(fichier)));
    }

    private SessionUser finance(HttpSession session) {
        Object user = session.getAttribute("user");
        if (user instanceof SessionUser acteur && "FINANCE".equals(acteur.getType())) return acteur;
        throw new SecurityException("Cette opération est réservée au service Finance.");
    }
}
