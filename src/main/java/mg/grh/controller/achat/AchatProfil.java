package mg.grh.controller.achat;

import lombok.AllArgsConstructor;
import lombok.Getter;
import mg.grh.web.SessionUser;

/** Rôles achat de l'utilisateur connecté, calculés à partir des tables GRH (role, departement). */
@Getter @AllArgsConstructor
public class AchatProfil {
    private final SessionUser user;
    /** Responsable d'au moins un département : crée des DA. */
    private final boolean demandeur;
    /** Directeur d'au moins un département : valide les DA de son département. */
    private final boolean directeurDepartement;
    /** Directeur du département Achat : stock, consultations, BC, surplus, réclamations, retours. */
    private final boolean directeurAchat;

    public Integer getId() { return user.getId(); }
    public boolean isDg() { return "DG".equals(user.getType()); }
    public boolean isFinance() { return "FINANCE".equals(user.getType()) || "COMPTABLE".equals(user.getType()); }
    public boolean isMagasinier() { return "MAGASINIER".equals(user.getType()); }
    public boolean isFournisseur() { return "FOURNISSEUR".equals(user.getType()); }
    /** Personnel interne de l'entreprise (tout sauf fournisseur). */
    public boolean isInterne() { return !isFournisseur(); }
    /** Peut suivre l'ensemble des achats (lecture). */
    public boolean isSuiviGlobal() { return directeurAchat || isDg() || isFinance() || isMagasinier(); }
}
