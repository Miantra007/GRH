package mg.grh.controller.achat;

import jakarta.servlet.http.HttpSession;
import mg.grh.service.achat.JournalAchatService;
import mg.grh.web.SessionUser;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/** Menu achat (rôles calculés) et badge des notifications achat non lues, disponibles dans toutes les pages. */
@ControllerAdvice
public class AchatModeleGlobal {

    private final AchatAcces acces;
    private final JournalAchatService journal;

    public AchatModeleGlobal(AchatAcces acces, JournalAchatService journal) {
        this.acces = acces;
        this.journal = journal;
    }

    @ModelAttribute("achat")
    public AchatProfil achat(HttpSession session) {
        Object u = session == null ? null : session.getAttribute("user");
        if (!(u instanceof SessionUser user) || "CANDIDAT".equals(user.getType())) return null;
        try {
            return acces.profil(session);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @ModelAttribute("notifsAchat")
    public long notifsAchat(HttpSession session) {
        Object u = session == null ? null : session.getAttribute("user");
        if (!(u instanceof SessionUser user) || "CANDIDAT".equals(user.getType())) return 0;
        try {
            return journal.nonLues(user.getId(), "FOURNISSEUR".equals(user.getType()));
        } catch (RuntimeException e) {
            return 0;
        }
    }
}
