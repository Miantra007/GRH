package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.service.achat.*;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Tableau de bord achat : les tâches en attente de l'utilisateur connecté, selon son rôle. */
@Controller
@RequestMapping("/achat")
public class AchatAccueilController {

    private final AchatAcces acces;
    private final DemandeAchatService demandes;
    private final StockAchatService stock;
    private final ConsultationAchatService consultations;
    private final BonCommandeService commandes;
    private final ReceptionAchatService receptions;
    private final ReclamationAchatService reclamations;
    private final RetourAchatService retours;
    private final FactureAchatService factures;
    private final PaiementAchatService paiements;
    private final JournalAchatService journal;

    public AchatAccueilController(AchatAcces acces, DemandeAchatService demandes, StockAchatService stock,
            ConsultationAchatService consultations, BonCommandeService commandes, ReceptionAchatService receptions,
            ReclamationAchatService reclamations, RetourAchatService retours, FactureAchatService factures,
            PaiementAchatService paiements, JournalAchatService journal) {
        this.acces = acces; this.demandes = demandes; this.stock = stock; this.consultations = consultations;
        this.commandes = commandes; this.receptions = receptions; this.reclamations = reclamations; this.retours = retours;
        this.factures = factures; this.paiements = paiements; this.journal = journal;
    }

    @GetMapping
    public String accueil(HttpSession session, Model model) {
        AchatProfil p = acces.profil(session);
        List<Map<String, Object>> taches = new ArrayList<>();
        Integer id = p.getId();
        if (p.isFournisseur()) {
            tache(taches, "Consultations auxquelles répondre", consultations.invitationsDuFournisseur(id).stream()
                    .filter(c -> c.estStatut("INVITE") && c.getConsultation().estStatut("EN_COURS")).count(), "/achat/fournisseur/consultations", "fa-file-signature");
            tache(taches, "Bons de commande à confirmer", commandes.commandesDuFournisseur(id).stream().filter(b -> b.estStatut("ENVOYE")).count(),
                    "/achat/fournisseur/commandes", "fa-file-invoice");
            tache(taches, "Réclamations à traiter", reclamations.duFournisseur(id).stream()
                    .filter(r -> r.estStatut("ENVOYEE") || r.estStatut("EN_ATTENTE_REPONSE")).count(), "/achat/fournisseur/reclamations", "fa-triangle-exclamation");
        } else {
            if (p.isDemandeur()) {
                tache(taches, "Mes demandes à corriger", demandes.mesDemandes(id).stream().filter(d -> d.estStatut("A_CORRIGER")).count(), "/achat/demandes", "fa-pen");
                tache(taches, "Mes demandes en brouillon", demandes.mesDemandes(id).stream().filter(d -> d.estStatut("BROUILLON")).count(), "/achat/demandes", "fa-cart-shopping");
            }
            if (p.isDirecteurDepartement() || p.isDg())
                tache(taches, "Demandes d'achat à valider", demandes.aValider(id, p.isDg()).size(), "/achat/demandes/a-valider", "fa-clipboard-check");
            if (p.isDirecteurAchat()) {
                tache(taches, "DA approuvées : stock à contrôler", stock.demandesAControler().size(), "/achat/stock/demandes", "fa-boxes-stacked");
                tache(taches, "DA à mettre en consultation", consultations.demandesAConsulter().size(), "/achat/consultations", "fa-scale-balanced");
                tache(taches, "Consultations en cours", consultations.consultations().stream().filter(c -> c.estStatut("EN_COURS")).count(), "/achat/consultations", "fa-envelope-open-text");
                tache(taches, "Bons de commande à créer", commandes.consultationsSansBc().size(), "/achat/commandes/a-creer", "fa-file-circle-plus");
                tache(taches, "Surplus à arbitrer", receptions.surplusEnAttente().size(), "/achat/surplus", "fa-layer-group");
                tache(taches, "Réclamations à envoyer / traiter", reclamations.toutes().stream()
                        .filter(r -> r.estStatut("BROUILLON") || (r.getDerniereReponse() != null && r.getDerniereReponse().getStatutDecision().est("PROPOSEE"))).count(),
                        "/achat/reclamations", "fa-triangle-exclamation");
                tache(taches, "Retours à autoriser", retours.retours().stream().filter(r -> r.estStatut("BROUILLON")).count(), "/achat/retours", "fa-truck-arrow-right");
            }
            if (p.isDg())
                tache(taches, "Choix de fournisseur à décider", consultations.aDecider().size(), "/achat/consultations", "fa-gavel");
            if (p.isMagasinier()) {
                tache(taches, "Sorties / distributions à effectuer", stock.distributions().size(), "/achat/stock/distributions", "fa-dolly");
                tache(taches, "Commandes à réceptionner", receptions.commandesAReceptionner().size(), "/achat/receptions", "fa-truck-ramp-box");
                tache(taches, "Bons de réception à valider", receptions.receptions().stream().filter(b -> b.estStatut("BROUILLON")).count(), "/achat/receptions", "fa-clipboard-list");
                tache(taches, "Retours à remettre au fournisseur", retours.retours().stream().filter(r -> r.estStatut("VALIDE")).count(), "/achat/retours", "fa-truck-arrow-right");
            }
            if (p.isFinance()) {
                tache(taches, "Factures bloquées / à contrôler", factures.factures().stream()
                        .filter(f -> f.estStatut("BLOQUEE") || f.estStatut("A_CONTROLER")).count(), "/achat/factures", "fa-receipt");
                tache(taches, "Factures à payer", paiements.facturesAPayer().size(), "/achat/paiements", "fa-money-bill-transfer");
            }
        }
        model.addAttribute("taches", taches);
        return "achat/accueil";
    }

    @GetMapping("/notifications")
    public String notifications(HttpSession session, Model model) {
        AchatProfil p = acces.profil(session);
        model.addAttribute("notifications", journal.notifications(p.getId(), p.isFournisseur()));
        journal.marquerLues(p.getId(), p.isFournisseur());
        return "achat/notifications";
    }

    private static void tache(List<Map<String, Object>> taches, String libelle, long nombre, String lien, String icone) {
        Map<String, Object> t = new LinkedHashMap<>();
        t.put("libelle", libelle);
        t.put("nombre", nombre);
        t.put("lien", lien);
        t.put("icone", icone);
        taches.add(t);
    }
}
