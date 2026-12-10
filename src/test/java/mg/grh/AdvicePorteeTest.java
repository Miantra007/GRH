package mg.grh;

import mg.grh.controller.achat.AchatBonCommandeController;
import mg.grh.controller.achat.AchatDemandeController;
import mg.grh.controller.achat.AchatFactureController;
import mg.grh.controller.achat.AchatReceptionController;
import mg.grh.controller.achat.PaiementAchatController;
import mg.grh.controller.web.AdminBesoinWebController;
import mg.grh.controller.web.WebBindingAdvice;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.method.HandlerTypePredicate;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WebBindingAdvice transforme les chaines vides des formulaires en null, ce qui est necessaire
 * pour ne pas violer les CHECK de la base. Les controleurs achat sont dans mg.grh.controller.achat
 * (au meme niveau que web) : ce test verifie qu'ils restent dans la portee de l'advice,
 * avec le meme predicat que celui utilise par Spring pour resoudre un @ControllerAdvice.
 */
class AdvicePorteeTest {

    @Test
    void lAdviceDeLiaisonCouvreLesControleursAchat() {
        ControllerAdvice annotation = WebBindingAdvice.class.getAnnotation(ControllerAdvice.class);
        HandlerTypePredicate portee = HandlerTypePredicate.builder()
                .basePackage(annotation.basePackages())
                .build();

        assertTrue(portee.test(AchatDemandeController.class), "controleur demande d'achat");
        assertTrue(portee.test(AchatBonCommandeController.class), "controleur bon de commande");
        assertTrue(portee.test(AchatReceptionController.class), "controleur reception");
        assertTrue(portee.test(AchatFactureController.class), "controleur facture");
        assertTrue(portee.test(PaiementAchatController.class), "controleur paiement");
        assertTrue(portee.test(AdminBesoinWebController.class), "controleurs web existants");
    }
}
