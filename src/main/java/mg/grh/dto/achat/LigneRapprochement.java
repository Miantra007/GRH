package mg.grh.dto.achat;

import lombok.AllArgsConstructor;
import lombok.Getter;
import mg.grh.model.achat.FactureLigne;

import java.math.BigDecimal;

/** Rapprochement à trois pièces d'une ligne : BC (commandé) / BR (reçu conforme) / facture (facturé). */
@Getter @AllArgsConstructor
public class LigneRapprochement {
    private final FactureLigne ligne;
    private final BigDecimal commandee;
    private final BigDecimal conforme;
    private final BigDecimal dejaFacturee;
    private final BigDecimal facturable;
    private final BigDecimal prixBc;
    private final BigDecimal tvaBc;
    private final BigDecimal ecartQuantite;
    private final boolean alertePrix;
    private final boolean alerteTva;
    private final BigDecimal montantConteste;

    public boolean estConforme() { return ecartQuantite.signum() == 0 && !alertePrix && !alerteTva; }
}
