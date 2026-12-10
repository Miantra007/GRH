package mg.grh;

import mg.grh.controller.web.AdminBesoinWebController;
import mg.grh.controller.web.WebBindingAdvice;
import mg.grh.controller.web.achat.AchatBonCommandeWebController;
import mg.grh.controller.web.achat.AchatFactureWebController;
import mg.grh.controller.web.achat.AchatReceptionWebController;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.method.HandlerTypePredicate;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * WebBindingAdvice transforme les chaines vides des formulaires en null, ce qui est necessaire
 * pour ne pas violer les CHECK de la base. Il est declare sur basePackages = "mg.grh.controller.web".
 * Ce test verifie que les controleurs achat, deplaces dans le sous-package .achat, restent dans sa
 * portee : c'est le meme predicat que celui utilise par Spring pour resoudre un @ControllerAdvice.
 */
class AdvicePorteeTest {

    @Test
    void lAdviceDeLiaisonCouvreLesControleursAchatDeplaces() {
        ControllerAdvice annotation = WebBindingAdvice.class.getAnnotation(ControllerAdvice.class);
        HandlerTypePredicate portee = HandlerTypePredicate.builder()
                .basePackage(annotation.basePackages())
                .build();

        assertTrue(portee.test(AchatFactureWebController.class), "controleur facture (module 7)");
        assertTrue(portee.test(AchatReceptionWebController.class), "controleur reception (module 6)");
        assertTrue(portee.test(AchatBonCommandeWebController.class), "controleur bon de commande (module 4)");
        assertTrue(portee.test(AdminBesoinWebController.class), "controleurs web existants");
    }
}
