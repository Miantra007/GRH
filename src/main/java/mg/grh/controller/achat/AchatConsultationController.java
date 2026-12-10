package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.dto.achat.DevisForm;
import mg.grh.dto.achat.LigneAConsulter;
import mg.grh.model.achat.Consultation;
import mg.grh.model.achat.ConsultationFournisseur;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.model.achat.DevisFournisseur;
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

/** Étapes 4 à 6 : consultation des fournisseurs, devis, analyse comparative, décision de la DG, paramètres de comparaison. */
@Controller
@RequestMapping("/achat")
public class AchatConsultationController {

    private final AchatAcces acces;
    private final ConsultationAchatService service;
    private final DemandeAchatService demandes;
    private final BonCommandeService commandes;
    private final ParametresComparaisonService parametres;
    private final FichierAchatService fichiers;
    private final JournalAchatService journal;

    public AchatConsultationController(AchatAcces acces, ConsultationAchatService service, DemandeAchatService demandes,
            BonCommandeService commandes, ParametresComparaisonService parametres, FichierAchatService fichiers, JournalAchatService journal) {
        this.acces = acces; this.service = service; this.demandes = demandes; this.commandes = commandes;
        this.parametres = parametres; this.fichiers = fichiers; this.journal = journal;
    }

    @GetMapping("/consultations")
    public String liste(HttpSession session, Model model) {
        AchatProfil p = lecture(session);
        model.addAttribute("consultations", service.consultations());
        model.addAttribute("aConsulter", p.isDirecteurAchat() ? service.demandesAConsulter() : List.of());
        model.addAttribute("aDecider", p.isDg() ? service.aDecider() : List.of());
        return "achat/consultations/liste";
    }

    @GetMapping("/consultations/nouvelle")
    public String nouvelle(@RequestParam Long daId, HttpSession session, Model model) {
        acces.directeurAchat(session);
        DemandeAchat da = demandes.demande(daId);
        List<LigneAConsulter> lignes = service.lignesAConsulter(da);
        if (lignes.isEmpty()) throw new IllegalStateException("Aucune quantité à acheter pour cette DA.");
        model.addAttribute("demande", da);
        model.addAttribute("lignes", lignes);
        model.addAttribute("fournisseurs", service.fournisseurs());
        model.addAttribute("nbMin", ConsultationAchatService.NB_MIN_FOURNISSEURS);
        return "achat/consultations/nouvelle";
    }

    @PostMapping("/consultations")
    public String creer(@RequestParam Long daId, @RequestParam(name = "fournisseurIds", required = false) List<Integer> fournisseurIds,
            @RequestParam(required = false) String commentaire, HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.directeurAchat(session);
        Consultation c = service.creer(daId, fournisseurIds, commentaire, p.getId());
        ra.addFlashAttribute("succes", "Consultation " + c.getNumero() + " créée, " + c.getFournisseurs().size() + " fournisseur(s) invité(s)."
                + (c.getFournisseurs().size() < ConsultationAchatService.NB_MIN_FOURNISSEURS
                ? " Attention : au moins " + ConsultationAchatService.NB_MIN_FOURNISSEURS + " fournisseurs sont recommandés (justifiez-le dans l'analyse)." : ""));
        return "redirect:/achat/consultations/" + c.getId();
    }

    @GetMapping("/consultations/{id}")
    public String detail(@PathVariable Long id, HttpSession session, Model model) {
        AchatProfil p = lecture(session);
        Consultation c = service.consultation(id);
        model.addAttribute("consultation", c);
        model.addAttribute("lignes", service.lignesAConsulter(c.getDemande()));
        model.addAttribute("autresFournisseurs", service.fournisseurs().stream()
                .filter(f -> c.getFournisseurs().stream().noneMatch(cf -> cf.getFournisseur().getId().equals(f.getId()))).toList());
        model.addAttribute("analyse", service.analyseValidee(id).orElse(null));
        model.addAttribute("devisRetenu", service.devisRetenu(c).orElse(null));
        model.addAttribute("commandes", commandes.commandesDe(c.getDemande().getId()));
        model.addAttribute("historique", journal.historique(ConsultationAchatService.ENTITE, id));
        model.addAttribute("nbMin", ConsultationAchatService.NB_MIN_FOURNISSEURS);
        model.addAttribute("peutGerer", p.isDirecteurAchat() && c.estStatut("EN_COURS"));
        return "achat/consultations/detail";
    }

    @PostMapping("/consultations/{id}/fournisseurs")
    public String ajouterFournisseur(@PathVariable Long id, @RequestParam Integer fournisseurId, HttpSession session, RedirectAttributes ra) {
        service.ajouterFournisseur(id, fournisseurId, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "Fournisseur invité.");
        return "redirect:/achat/consultations/" + id;
    }

    @PostMapping("/consultations/{id}/fournisseurs/{cfId}/statut")
    public String statutInvitation(@PathVariable Long id, @PathVariable Long cfId, @RequestParam String statut,
            @RequestParam(required = false) String commentaire, HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.directeurAchat(session);
        if (!"SANS_REPONSE".equals(statut) && !"REFUSE".equals(statut)) throw new IllegalArgumentException("Statut invalide.");
        verifierInvitation(id, cfId);
        service.changerStatutInvitation(cfId, statut, p.getId(), commentaire);
        ra.addFlashAttribute("succes", "Réponse du fournisseur mise à jour.");
        return "redirect:/achat/consultations/" + id;
    }

    @GetMapping("/consultations/{id}/devis/{cfId}")
    public String devisFormulaire(@PathVariable Long id, @PathVariable Long cfId, HttpSession session, Model model) {
        acces.directeurAchat(session);
        ConsultationFournisseur cf = verifierInvitation(id, cfId);
        model.addAttribute("invitation", cf);
        model.addAttribute("lignes", service.lignesAConsulter(cf.getConsultation().getDemande()));
        model.addAttribute("formulaire", new DevisForm());
        model.addAttribute("action", "/achat/consultations/" + id + "/devis/" + cfId);
        model.addAttribute("retour", "/achat/consultations/" + id);
        return "achat/consultations/devis";
    }

    @PostMapping("/consultations/{id}/devis/{cfId}")
    public String enregistrerDevis(@PathVariable Long id, @PathVariable Long cfId, @ModelAttribute DevisForm formulaire,
            @RequestParam(name = "pdf", required = false) MultipartFile pdf, HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.directeurAchat(session);
        verifierInvitation(id, cfId);
        String chemin = fichiers.enregistrerPdf(pdf, "devis", "Devis original");
        service.enregistrerDevis(cfId, formulaire, chemin, p.getId(), false);
        ra.addFlashAttribute("succes", "Devis enregistré.");
        return "redirect:/achat/consultations/" + id;
    }

    @PostMapping("/consultations/{id}/analyse")
    public String analyser(@PathVariable Long id, @RequestParam(required = false) String commentaire, HttpSession session, RedirectAttributes ra) {
        service.analyser(id, commentaire, acces.directeurAchat(session).getId());
        ra.addFlashAttribute("succes", "Analyse comparative calculée et transmise à la Direction générale.");
        return "redirect:/achat/consultations/" + id + "/comparatif";
    }

    @GetMapping("/consultations/{id}/comparatif")
    public String comparatif(@PathVariable Long id, HttpSession session, Model model) {
        AchatProfil p = lecture(session);
        Consultation c = service.consultation(id);
        model.addAttribute("consultation", c);
        model.addAttribute("analyse", service.analyseValidee(id).orElseThrow(() -> new IllegalStateException("Aucune analyse transmise pour cette consultation.")));
        model.addAttribute("devisRetenu", service.devisRetenu(c).orElse(null));
        model.addAttribute("peutDecider", p.isDg() && c.estStatut("EN_COURS"));
        return "achat/consultations/comparatif";
    }

    @PostMapping("/consultations/{id}/decision")
    public String decider(@PathVariable Long id, @RequestParam String decision, @RequestParam(required = false) Long devisId,
            @RequestParam(required = false) String motif, HttpSession session, RedirectAttributes ra) {
        service.decider(id, decision, devisId, motif, acces.dg(session).getId());
        ra.addFlashAttribute("succes", switch (decision) {
            case "FOURNISSEUR_RETENU" -> "Fournisseur retenu : le Directeur Achat peut préparer le bon de commande.";
            case "RECONSULTATION" -> "Nouvelle consultation demandée.";
            case "PRECISIONS" -> "Précisions demandées au Directeur Achat.";
            default -> "Achat rejeté.";
        });
        return "redirect:/achat/consultations/" + id;
    }

    @GetMapping("/devis/{id}/pdf")
    public ResponseEntity<Resource> devisPdf(@PathVariable Long id, HttpSession session) {
        AchatProfil p = acces.profil(session);
        DevisFournisseur d = service.devis(id);
        boolean autorise = p.isDirecteurAchat() || p.isDg() || p.isFinance() || (p.isFournisseur() && d.getConsultationFournisseur().getFournisseur().getId().equals(p.getId()));
        if (!autorise) throw new SecurityException("Accès refusé à ce devis.");
        return AchatFormat.document(fichiers.chemin(d.getFichierPdf()), "application/pdf", "devis-" + id + ".pdf");
    }

    @GetMapping("/parametres-comparaison")
    public String parametres(HttpSession session, Model model) {
        AchatProfil p = lecture(session);
        model.addAttribute("criteres", parametres.criteres());
        model.addAttribute("seuils", parametres.seuilsEnVigueur());
        model.addAttribute("historique", parametres.historiqueSeuils());
        model.addAttribute("modifiable", p.isDg());
        return "achat/consultations/parametres";
    }

    @PostMapping("/parametres-comparaison")
    public String enregistrerParametres(@RequestParam Map<String, String> valeurs, HttpSession session, RedirectAttributes ra) {
        AchatProfil p = acces.dg(session);
        Map<String, BigDecimal> poids = new java.util.HashMap<>();
        Map<String, BigDecimal> seuils = new java.util.HashMap<>();
        valeurs.forEach((cle, v) -> {
            if (v == null || v.isBlank()) return;
            BigDecimal n;
            try { n = new BigDecimal(v.trim().replace(',', '.')); }
            catch (NumberFormatException e) { throw new IllegalArgumentException("Valeur numérique invalide : " + v); }
            if (cle.startsWith("poids_")) poids.put(cle.substring(6), n);
            else if (cle.startsWith("seuil_")) seuils.put(cle.substring(6), n);
        });
        parametres.enregistrer(poids, seuils, p.getId());
        ra.addFlashAttribute("succes", "Paramètres de comparaison enregistrés (les analyses déjà calculées restent figées).");
        return "redirect:/achat/parametres-comparaison";
    }

    /** Consultations, devis et comparatifs : Directeur Achat, DG et Finance (le magasin ne choisit pas le fournisseur). */
    private AchatProfil lecture(HttpSession session) {
        AchatProfil p = acces.profil(session);
        if (!(p.isDirecteurAchat() || p.isDg() || p.isFinance()))
            throw new SecurityException("Les consultations et les prix des fournisseurs sont réservés au Directeur Achat, à la DG et à la Finance.");
        return p;
    }

    /** L'invitation doit appartenir à la consultation de l'URL. */
    private ConsultationFournisseur verifierInvitation(Long consultationId, Long cfId) {
        ConsultationFournisseur cf = service.invitation(cfId);
        if (!cf.getConsultation().getId().equals(consultationId)) throw new SecurityException("Invitation hors de cette consultation.");
        return cf;
    }

}
