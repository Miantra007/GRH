package mg.grh.dto.achat;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;

/** Montant dû d'une facture : TTC - avoirs - paiements. Statut : A_PAYER, PARTIELLEMENT_PAYEE, SOLDEE. */
@Getter @AllArgsConstructor
public class SituationFacture {
    private final BigDecimal montantTtc;
    private final BigDecimal avoirsTtc;
    private final BigDecimal paye;
    private final BigDecimal reste;
    private final String statutPaiement;
}
