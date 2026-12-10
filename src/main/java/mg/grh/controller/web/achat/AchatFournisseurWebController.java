package mg.grh.controller.web.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.ProformaForm;
import mg.grh.dto.achat.FactureForm;
import mg.grh.model.achat.BonCommande;
import mg.grh.model.achat.DaLigne;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.model.achat.Fournisseur;
import mg.grh.model.achat.Proforma;
import mg.grh.service.achat.BonCommandeService;
import mg.grh.service.achat.ConsultationFournisseurService;
import mg.grh.service.achat.FactureAchatService;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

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
    private final FactureAchatService factures;
    private final Path factureDirectory;

    public AchatFournisseurWebController(ConsultationFournisseurService consultations, BonCommandeService commandes,
            FactureAchatService factures, @Value("${grh.achat.factures-dir:uploads/achat/factures}") String factureDirectory) {
        this.consultations = consultations;
        this.commandes = commandes;
        this.factures = factures;
        this.factureDirectory = Path.of(factureDirectory).toAbsolutePath().normalize();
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
            model.addAttribute("factures", factures.facturesFournisseur(moi.getId()).stream()
                    .filter(f -> f.getBonCommande().getId().equals(bc.getId())).toList());
            return "achat/fournisseur/commande-detail";
        } catch (RuntimeException e) {
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/fournisseur/commandes";
        }
    }

    /** Le fournisseur transmet sa facture officielle depuis le BC qui lui a été adressé. */
    @GetMapping("/commandes/{id}/facture")
    public String formulaireFacture(@PathVariable Integer id, HttpSession session, Model model, RedirectAttributes ra) {
        try {
            Fournisseur moi = moi(session);
            BonCommande bc = commandes.commandeDuFournisseur(id, moi.getId());
            if (bc.getDateEnvoi() == null) throw new SecurityException("La facture ne peut être transmise qu'après l'envoi du BC.");
            var version = commandes.versionCourante(id);
            FactureForm form = new FactureForm(); form.setBcId(id); form.setDateFacture(LocalDate.now());
            version.getLignes().forEach(l -> {
                FactureForm.Ligne ligne = new FactureForm.Ligne();
                ligne.setBcLigneId(l.getLigne().getId());
                ligne.setQuantiteFacturee(java.math.BigDecimal.ZERO);
                ligne.setPrixUnitaire(l.getPrixUnitaire());
                ligne.setTauxTvaId(l.getTauxTva() == null ? null : l.getTauxTva().getId());
                form.getLignes().add(ligne);
            });
            model.addAttribute("fournisseur", moi); model.addAttribute("commande", bc);
            model.addAttribute("version", version); model.addAttribute("tauxTva", factures.tauxTva());
            model.addAttribute("formulaire", form);
            return "achat/fournisseur/facture-form";
        } catch (RuntimeException e) { ra.addFlashAttribute("erreur", message(e)); return "redirect:/achat/fournisseur/commandes"; }
    }

    @PostMapping("/commandes/{id}/facture")
    public String transmettreFacture(@PathVariable Integer id, @ModelAttribute("formulaire") FactureForm form,
            @RequestParam("document") MultipartFile document, HttpSession session, RedirectAttributes ra) {
        Path saved = null;
        try {
            Fournisseur moi = moi(session);
            BonCommande bc = commandes.commandeDuFournisseur(id, moi.getId());
            if (!id.equals(form.getBcId())) throw new SecurityException("Le bon de commande transmis ne correspond pas à l'URL.");
            if (document == null || document.isEmpty() || document.getSize() > 10 * 1024 * 1024)
                throw new IllegalArgumentException("Joignez le PDF original de la facture (10 Mo maximum).");
            byte[] header = document.getBytes();
            if (header.length < 5 || header[0] != '%' || header[1] != 'P' || header[2] != 'D' || header[3] != 'F' || header[4] != '-')
                throw new IllegalArgumentException("Le document joint doit être un fichier PDF valide.");
            Path directory = factureDirectory.resolve(moi.getId().toString()).normalize();
            if (!directory.startsWith(factureDirectory)) throw new SecurityException("Chemin de stockage invalide.");
            Files.createDirectories(directory);
            String filename = UUID.randomUUID() + ".pdf";
            saved = directory.resolve(filename);
            Files.copy(document.getInputStream(), saved, StandardCopyOption.REPLACE_EXISTING);
            String relativePath = factureDirectory.relativize(saved).toString().replace('\\', '/');
            var facture = factures.enregistrerFournisseur(moi.getId(), form, relativePath);
            ra.addFlashAttribute("succes", "Facture " + facture.getNumeroFacture() + " transmise au service comptable pour rapprochement après réception.");
            return "redirect:/achat/fournisseur/commandes/" + bc.getId();
        } catch (RuntimeException | IOException e) {
            if (saved != null) try { Files.deleteIfExists(saved); } catch (IOException ignored) { }
            ra.addFlashAttribute("erreur", message(e));
            return "redirect:/achat/fournisseur/commandes/" + id + "/facture";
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

    private String message(Exception e) {
        return e.getMessage() == null ? "Une erreur est survenue." : e.getMessage();
    }
}
