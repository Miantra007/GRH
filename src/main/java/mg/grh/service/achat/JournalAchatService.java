package mg.grh.service.achat;

import mg.grh.model.Departement;
import mg.grh.repository.DepartementRepository;
import mg.grh.repository.ResponsableRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

/**
 * Historique (historique_achat) et notifications (notification_achat) du processus d'achat.
 * Chaque décision importante est tracée : auteur, date, action, commentaire.
 */
@Service
public class JournalAchatService {

    private final JdbcTemplate jdbc;
    private final ResponsableRepository responsables;
    private final DepartementRepository departements;

    public JournalAchatService(JdbcTemplate jdbc, ResponsableRepository responsables, DepartementRepository departements) {
        this.jdbc = jdbc;
        this.responsables = responsables;
        this.departements = departements;
    }

    // ------------------------------------------------------------------ historique

    @Transactional
    public void historiser(String entite, Long idEntite, String action, Integer idResponsable, String commentaire) {
        jdbc.update("INSERT INTO historique_achat (entite, id_entite, action, id_responsable, commentaire) VALUES (?, ?, ?, ?, ?)",
                entite, idEntite, tronquer(action, 50), idResponsable, commentaire);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> historique(String entite, Long idEntite) {
        return jdbc.queryForList("""
            SELECT h.date_action, h.action, h.commentaire, r.email AS auteur
            FROM historique_achat h LEFT JOIN responsable r ON r.id_responsable = h.id_responsable
            WHERE h.entite = ? AND h.id_entite = ? ORDER BY h.date_action, h.id_historique
            """, entite, idEntite);
    }

    /** Historique de toute une DA : la DA et toutes les pièces qui en découlent. */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> historiqueDossier(Long daId) {
        return jdbc.queryForList("""
            SELECT h.date_action, h.entite, h.action, h.commentaire, r.email AS auteur
            FROM historique_achat h LEFT JOIN responsable r ON r.id_responsable = h.id_responsable
            WHERE (h.entite = 'DEMANDE_ACHAT' AND h.id_entite = ?)
               OR (h.entite = 'CONSULTATION' AND h.id_entite IN (SELECT id_consultation FROM consultation WHERE id_da = ?))
               OR (h.entite = 'BON_COMMANDE' AND h.id_entite IN (SELECT id_bc FROM bon_commande WHERE id_da = ?))
            ORDER BY h.date_action, h.id_historique
            """, daId, daId, daId);
    }

    // ------------------------------------------------------------------ notifications

    @Transactional
    public void notifierResponsable(Integer idResponsable, String titre, String message, String lien) {
        if (idResponsable == null) return;
        jdbc.update("INSERT INTO notification_achat (id_responsable, titre, message, lien_interne) VALUES (?, ?, ?, ?)",
                idResponsable, tronquer(titre, 150), message, lien);
    }

    /** Notification adressée au compte fournisseur (colonne id_fournisseur). */
    @Transactional
    public void notifierFournisseur(Integer idFournisseur, String titre, String message, String lien) {
        if (idFournisseur == null) return;
        jdbc.update("INSERT INTO notification_achat (id_fournisseur, titre, message, lien_interne) VALUES (?, ?, ?, ?)",
                idFournisseur, tronquer(titre, 150), message, lien);
    }

    /** Notifie tous les comptes d'un rôle GRH (ex. « Direction générale », « Financier », « Magasinier »). */
    @Transactional
    public void notifierRole(String role, String titre, String message, String lien) {
        responsables.findByRoleLibelle(role).forEach(r -> notifierResponsable(r.getId(), titre, message, lien));
    }

    @Transactional
    public void notifierDirecteurAchat(String titre, String message, String lien) {
        departements.findFirstByNomDeptIgnoreCase(Departement.NOM_SERVICE_ACHAT)
                .map(Departement::getDirecteur)
                .ifPresent(d -> notifierResponsable(d.getId(), titre, message, lien));
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> notifications(Integer idCompte, boolean fournisseur) {
        return jdbc.queryForList("SELECT * FROM notification_achat WHERE " + (fournisseur ? "id_fournisseur" : "id_responsable")
                + " = ? ORDER BY date_creation DESC, id_notification DESC LIMIT 100", idCompte);
    }

    @Transactional(readOnly = true)
    public long nonLues(Integer idCompte, boolean fournisseur) {
        Long n = jdbc.queryForObject("SELECT count(*) FROM notification_achat WHERE lu = FALSE AND "
                + (fournisseur ? "id_fournisseur" : "id_responsable") + " = ?", Long.class, idCompte);
        return n == null ? 0 : n;
    }

    @Transactional
    public void marquerLues(Integer idCompte, boolean fournisseur) {
        jdbc.update("UPDATE notification_achat SET lu = TRUE WHERE lu = FALSE AND "
                + (fournisseur ? "id_fournisseur" : "id_responsable") + " = ?", idCompte);
    }

    private static String tronquer(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max);
    }
}
