package mg.grh.dto.achat;

import lombok.AllArgsConstructor;
import lombok.Getter;
import mg.grh.model.achat.BcLigne;

import java.math.BigDecimal;

/**
 * État d'une ligne de BC vis-à-vis des livraisons.
 * RLA = quantité commandée - quantité cumulée reçue conforme - quantité annulée officiellement.
 */
@Getter @AllArgsConstructor
public class LigneReception {
    private final BcLigne ligne;
    private final BigDecimal commandee;
    private final BigDecimal recue;
    private final BigDecimal acceptee;
    private final BigDecimal surplusAccepte;
    private final BigDecimal surplusEnAttente;
    private final BigDecimal reclamee;
    private final BigDecimal conforme;
    private final BigDecimal annulee;
    private final BigDecimal rla;

    public boolean estSoldee() { return rla.signum() == 0; }
}
