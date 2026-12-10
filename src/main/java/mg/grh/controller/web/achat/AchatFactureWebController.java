package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.FactureForm;
import mg.grh.dto.achat.LigneFacturable;
import mg.grh.dto.achat.ToleranceFactureForm;
import mg.grh.dto.achat.AvoirForm;
import mg.grh.model.achat.FactureFournisseur;
import mg.grh.model.achat.ToleranceFacture;
import mg.grh.service.achat.FactureAchatService;
import mg.grh.service.achat.ConsultationFournisseurService;
import mg.grh.service.achat.PaiementAchatService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.InputStreamResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import java.nio.file.Files;
import java.nio.file.Path;
import java.io.IOException;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;

/** Module 7 : écrans de la facture fournisseur et du rapprochement à 3 pièces. */
@Controller @RequestMapping("/achat/factures")
public class AchatFactureWebController {

    private final FactureAchatService service;
    private final ConsultationFournisseurService consultations;
    private final PaiementAchatService paiements;
    private final Path factureDirectory;
    public AchatFactureWebController(FactureAchatService service, ConsultationFournisseurService consultations, PaiementAchatService paiements,
            @Value("${grh.achat.factures-dir:uploads/achat/factures}") String factureDirectory) {
        this.service = service; this.consultations = consultations; this.paiements = paiements;
        this.factureDirectory = Path.of(factureDirectory).toAbsolutePath().normalize();
    }

    @GetMapping public String liste(HttpSession session, Model model) {
        SessionUser u = autorise(session, "COMPTABLE", "FINANCE", "ACHETEUR", "DG");
        model.addAttribute("factures", service.factures());
        model.addAttribute("tolerance", service.tolerance());
        model.addAttribute("peutSaisir", "COMPTABLE".equals(u.getType()));
        return "achat/factures/liste";
    }

    /** 7.3 : écran de configuration des tolérances de prix et de quantité. */
    @GetMapping("/parametres") public String parametres(HttpSession session, Model model) {
        autorise(session, "FINANCE", "DG");
        ToleranceFacture t = service.tolerance();
        ToleranceFactureForm form = new ToleranceFactureForm();
        form.setTolerancePrixPct(t.getTolerancePrixPct());
        form.setToleranceQtePct(t.getToleranceQtePct());
        model.addAttribute("formulaire", form);
        model.addAttribute("tolerance", t);
        return "achat/factures/parametres";
    }

    @PostMapping("/parametres") public String enregistrerParametres(HttpSession session,
            @ModelAttribute("formulaire") ToleranceFactureForm form, Model model, RedirectAttributes ra) {
        try {
            service.enregistrerTolerance(autorise(session, "FINANCE", "DG").getId(), form);
            ra.addFlashAttribute("succes", "Tolérances du rapprochement mises à jour.");
            return "redirect:/achat/factures/parametres";
        } catch (RuntimeException e) {
            model.addAttribute("erreur", message(e));
            model.addAttribute("formulaire", form);
            model.addAttribute("tolerance", service.tolerance());
            return "achat/factures/parametres";
        }
    }

    /** 7.1 : saisie d'une facture fournisseur sur un BC déjà réceptionné. */
    @GetMapping("/nouveau") public String nouveau(@RequestParam(required = false) Integer bcId, HttpSession session,
            Model model, RedirectAttributes ra) {
        try {
            comptable(session);
            model.addAttribute("commandes", service.commandesFacturables());
            model.addAttribute("tauxTva", service.tauxTva());
            if (bcId != null) {
                List<LigneFacturable> lignes = service.lignesFacturables(bcId);
                FactureForm form = new FactureForm();
                form.setBcId(bcId);
                form.setDateFacture(LocalDate.now());
                for (LigneFacturable l : lignes) {
                    FactureForm.Ligne e = new FactureForm.Ligne();
                    e.setBcLigneId(l.getLigne().getId());
                    e.setFacturee(l.getQteFacturable().signum() > 0);
                    e.setQuantiteFacturee(l.getQteFacturable());
                    e.setPrixUnitaire(l.getPrixBc());
                    e.setTauxTvaId(l.getTauxTva() == null ? null : l.getTauxTva().getId());
                    form.getLignes().add(e);
                }
                model.addAttribute("formulaire", form);
                model.addAttribute("lignes", lignes);
                model.addAttribute("commande", lignes.isEmpty() ? null : lignes.get(0).getLigne().getBonCommande());
            }
            return "achat/factures/nouveau";
        } catch (RuntimeException e) {
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/factures";
        }
    }

    @PostMapping public String enregistrer(HttpSession session, @ModelAttribute("formulaire") FactureForm form,
            @RequestParam("document") MultipartFile document, RedirectAttributes ra) {
        Path saved = null;
        try {
            if (document == null || document.isEmpty() || document.getSize() > 10 * 1024 * 1024)
                throw new IllegalArgumentException("Joignez le PDF original de la facture (10 Mo maximum).");
            byte[] header = document.getBytes();
            if (header.length < 5 || header[0] != '%' || header[1] != 'P' || header[2] != 'D' || header[3] != 'F' || header[4] != '-')
                throw new IllegalArgumentException("Le document joint doit être un fichier PDF valide.");
            SessionUser acteur = comptable(session);
            Path directory = factureDirectory.resolve("comptabilite").resolve(acteur.getId().toString()).normalize();
            if (!directory.startsWith(factureDirectory)) throw new SecurityException("Chemin de stockage invalide.");
            Files.createDirectories(directory);
            saved = directory.resolve(UUID.randomUUID() + ".pdf");
            Files.copy(document.getInputStream(), saved, StandardCopyOption.REPLACE_EXISTING);
            String relativePath = factureDirectory.relativize(saved).toString().replace('\\', '/');
            FactureFournisseur f = service.enregistrer(acteur.getId(), form, relativePath);
            ra.addFlashAttribute("succes", "Facture " + f.getNumeroInterne() + " enregistrée. Lancez le rapprochement à 3 pièces.");
            return "redirect:/achat/factures/" + f.getId();
        } catch (RuntimeException | IOException e) {
            if (saved != null) try { Files.deleteIfExists(saved); } catch (IOException ignored) { }
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/factures/nouveau" + (form != null && form.getBcId() != null ? "?bcId=" + form.getBcId() : "");
        }
    }

    /** 7.2 et 7.6 : comparaison ligne par ligne, montants HT / TVA / TTC et part bloquée. */
    @GetMapping("/{id}") public String detail(@PathVariable Integer id, HttpSession session, Model model) {
        SessionUser u = autorise(session, "COMPTABLE", "FINANCE", "ACHETEUR", "DG");
        FactureFournisseur f = service.facture(id);
        model.addAttribute("facture", f);
        model.addAttribute("commande", f.getBonCommande());
        model.addAttribute("receptions", service.receptionsDuBc(f.getBonCommande().getId()));
        model.addAttribute("resultat", service.rapprochement(id));
        model.addAttribute("avoirs", paiements.avoirs(id));
        model.addAttribute("peutCreerAvoir", "FINANCE".equals(u.getType()) && !Boolean.TRUE.equals(f.getAnnulee()));
        model.addAttribute("avoirForm", new AvoirForm());
        model.addAttribute("tauxTvaAvoir", service.tauxTva());
        model.addAttribute("peutRapprocher", List.of("COMPTABLE", "FINANCE").contains(u.getType())
                && !Boolean.TRUE.equals(f.getAnnulee()) && !f.estException() && "A_PAYER".equals(f.getStatutPaiement().getLibelle())
                && service.aReceptionValideeAvecBl(f.getBonCommande().getId()));
        model.addAttribute("peutResoudre", "FINANCE".equals(u.getType()) && f.estBloquee() && !Boolean.TRUE.equals(f.getAnnulee()));
        return "achat/factures/detail";
    }

    @GetMapping("/{id}/document")
    public ResponseEntity<InputStreamResource> document(@PathVariable Integer id, HttpSession session) throws IOException {
        SessionUser u = user(session);
        FactureFournisseur facture = service.facture(id);
        if ("FOURNISSEUR".equals(u.getType())) {
            Integer ownId = consultations.fournisseurDuCompte(u.getId()).getId();
            if (!ownId.equals(facture.getFournisseur().getId())) throw new SecurityException("Cette facture n'appartient pas au fournisseur connecté.");
        } else if (!List.of("COMPTABLE", "FINANCE", "ACHETEUR", "DG").contains(u.getType())) {
            throw new SecurityException("Accès réservé aux acteurs du processus achat.");
        }
        if (facture.getDocumentPath() == null) throw new IllegalStateException("Aucun document original n'est associé à cette facture.");
        Path fichier = factureDirectory.resolve(facture.getDocumentPath()).normalize();
        if (!fichier.startsWith(factureDirectory) || !Files.isRegularFile(fichier)) throw new IllegalStateException("Le document original est introuvable.");
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"facture-" + id + ".pdf\"")
                .body(new InputStreamResource(Files.newInputStream(fichier)));
    }

    @GetMapping("/{id}/avoirs/{avoirId}/document")
    public ResponseEntity<InputStreamResource> documentAvoir(@PathVariable Integer id, @PathVariable Integer avoirId, HttpSession session) throws IOException {
        autorise(session, "FINANCE", "COMPTABLE", "ACHETEUR", "DG");
        String path = paiements.avoirs(id).stream().filter(a -> ((Number) a.get("id_avoir")).intValue() == avoirId)
                .map(a -> (String) a.get("document_path")).findFirst().orElseThrow(() -> new IllegalArgumentException("Avoir introuvable."));
        Path fichier = factureDirectory.resolve(path).normalize();
        if (!fichier.startsWith(factureDirectory) || !Files.isRegularFile(fichier)) throw new IllegalStateException("Le document original est introuvable.");
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"avoir-" + avoirId + ".pdf\"")
                .body(new InputStreamResource(Files.newInputStream(fichier)));
    }

    @PostMapping("/{id}/avoirs")
    public String enregistrerAvoir(@PathVariable Integer id, @ModelAttribute("avoirForm") AvoirForm form,
            @RequestParam("document") MultipartFile document, HttpSession session, RedirectAttributes ra) {
        Path saved = null;
        try {
            SessionUser finance = autorise(session, "FINANCE");
            if (document == null || document.isEmpty() || document.getSize() > 10 * 1024 * 1024)
                throw new IllegalArgumentException("Joignez le PDF original de l'avoir (10 Mo maximum).");
            byte[] head = document.getBytes();
            if (head.length < 5 || head[0] != '%' || head[1] != 'P' || head[2] != 'D' || head[3] != 'F' || head[4] != '-')
                throw new IllegalArgumentException("Le document joint doit être un PDF valide.");
            Path directory = factureDirectory.resolve("avoirs").resolve(finance.getId().toString()).normalize();
            if (!directory.startsWith(factureDirectory)) throw new SecurityException("Chemin de stockage invalide.");
            Files.createDirectories(directory);
            saved = directory.resolve(UUID.randomUUID() + ".pdf");
            Files.copy(document.getInputStream(), saved, StandardCopyOption.REPLACE_EXISTING);
            String relativePath = factureDirectory.relativize(saved).toString().replace('\\', '/');
            paiements.enregistrerAvoir(id, form, finance.getId(), relativePath);
            ra.addFlashAttribute("succes", "Avoir fournisseur enregistré et déduit du solde à payer.");
        } catch (RuntimeException | IOException e) {
            if (saved != null) try { Files.deleteIfExists(saved); } catch (IOException ignored) { }
            ra.addFlashAttribute("erreur", message(e));
        }
        return "redirect:/achat/factures/" + id;
    }

    @PostMapping("/{id}/rapprocher") public String rapprocher(@PathVariable Integer id, HttpSession session, RedirectAttributes ra) {
        try {
            boolean conforme = service.rapprocher(id, autorise(session, "COMPTABLE", "FINANCE").getId());
            ra.addFlashAttribute(conforme ? "succes" : "erreur", conforme
                    ? "Rapprochement conforme : la facture peut être comptabilisée puis payée."
                    : "Facture non conforme : le paiement est bloqué.");
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/factures/" + id;
    }

    /** 7.5 : exception motivée autorisée par la finance. */
    @PostMapping("/{id}/exception") public String exception(@PathVariable Integer id, HttpSession session,
            @RequestParam(required = false) String motif, RedirectAttributes ra) {
        try {
            service.autoriserException(id, autorise(session, "FINANCE").getId(), motif);
            ra.addFlashAttribute("succes", "Exception motivée enregistrée : la facture devient payable.");
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/factures/" + id;
    }

    /** 7.5 : autre issue du litige, la facture est rejetée au fournisseur. */
    @PostMapping("/{id}/annuler") public String annuler(@PathVariable Integer id, HttpSession session,
            @RequestParam(required = false) String motif, RedirectAttributes ra) {
        try {
            service.annuler(id, autorise(session, "FINANCE", "COMPTABLE").getId(), motif);
            ra.addFlashAttribute("succes", "Facture rejetée au fournisseur : la quantité redevient facturable.");
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); }
        return "redirect:/achat/factures/" + id;
    }

    private SessionUser user(HttpSession s) {
        Object u = s.getAttribute("user");
        if (u instanceof SessionUser v) return v;
        throw new SecurityException("Connexion requise.");
    }
    private SessionUser autorise(HttpSession s, String... types) {
        SessionUser u = user(s);
        if (Arrays.asList(types).contains(u.getType())) return u;
        throw new SecurityException("Accès réservé aux acteurs de la facturation.");
    }
    private SessionUser comptable(HttpSession s) { return autorise(s, "COMPTABLE"); }
    private String message(Exception e) { return e.getMessage() == null ? "Une erreur est survenue." : e.getMessage(); }
}
