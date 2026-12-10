package mg.grh.dto.achat;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/** Montant d'un paiement affecté à une facture. */
@Getter @Setter
public class AffectationPaiementForm {
    private Long idFacture;
    private BigDecimal montant;
}
