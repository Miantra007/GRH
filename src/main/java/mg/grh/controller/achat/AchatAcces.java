package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.model.Departement;
import mg.grh.repository.DepartementRepository;
import mg.grh.web.SessionUser;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Contrôle d'accès du module achat, fait côté serveur (jamais en masquant seulement les boutons).
 * L'identité vient toujours de la session : un fournisseur ne peut pas usurper un autre id_fournisseur.
 */
@Component
public class AchatAcces {

    private final DepartementRepository departements;

    public AchatAcces(DepartementRepository departements) { this.departements = departements; }

    public SessionUser utilisateur(HttpSession session) {
        Object u = session == null ? null : session.getAttribute("user");
        if (u instanceof SessionUser user && !"CANDIDAT".equals(user.getType())) return user;
        throw new SecurityException("Connectez-vous avec un compte de l'entreprise ou un compte fournisseur.");
    }

    public AchatProfil profil(HttpSession session) {
        SessionUser u = utilisateur(session);
        if ("FOURNISSEUR".equals(u.getType())) return new AchatProfil(u, false, false, false);
        boolean demandeur = !departements.findByResponsableId(u.getId()).isEmpty();
        boolean directeur = !departements.findByDirecteurId(u.getId()).isEmpty();
        boolean directeurAchat = "DIRECTEUR".equals(u.getType()) && departements.findFirstByNomDeptIgnoreCase(Departement.NOM_SERVICE_ACHAT)
                .map(d -> d.estDirige(u.getId())).orElse(false);
        return new AchatProfil(u, demandeur, directeur, directeurAchat);
    }

    public List<Departement> departementsGeres(Integer userId) { return departements.findByResponsableId(userId); }

    public List<Departement> departementsDiriges(Integer userId) { return departements.findByDirecteurId(userId); }

    public AchatProfil interne(HttpSession session) {
        AchatProfil p = profil(session);
        if (p.isFournisseur()) throw new SecurityException("Espace réservé au personnel de l'entreprise.");
        return p;
    }

    public AchatProfil directeurAchat(HttpSession session) {
        AchatProfil p = profil(session);
        if (!p.isDirecteurAchat()) throw new SecurityException("Action réservée au Directeur Achat.");
        return p;
    }

    public AchatProfil dg(HttpSession session) {
        AchatProfil p = profil(session);
        if (!p.isDg()) throw new SecurityException("Action réservée à la Direction générale.");
        return p;
    }

    public AchatProfil finance(HttpSession session) {
        AchatProfil p = profil(session);
        if (!p.isFinance()) throw new SecurityException("Action réservée au service Finance.");
        return p;
    }

    public AchatProfil magasinier(HttpSession session) {
        AchatProfil p = profil(session);
        if (!p.isMagasinier()) throw new SecurityException("Action réservée au Magasinier.");
        return p;
    }

    public AchatProfil fournisseur(HttpSession session) {
        AchatProfil p = profil(session);
        if (!p.isFournisseur()) throw new SecurityException("Espace réservé aux comptes fournisseurs.");
        return p;
    }

    /** Suivi global (lecture) : Directeur Achat, DG, Finance, Magasinier. */
    public AchatProfil suivi(HttpSession session) {
        AchatProfil p = profil(session);
        if (!p.isSuiviGlobal()) throw new SecurityException("Accès réservé au service achat, à la DG, à la Finance et au magasin.");
        return p;
    }

    /** Directeur Achat ou Magasinier (opérations de stock, réceptions, retours). */
    public AchatProfil achatOuMagasin(HttpSession session) {
        AchatProfil p = profil(session);
        if (!(p.isDirecteurAchat() || p.isMagasinier())) throw new SecurityException("Action réservée au Directeur Achat ou au Magasinier.");
        return p;
    }
}
