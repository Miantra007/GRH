package mg.grh.dto.achat;

import lombok.AllArgsConstructor;
import lombok.Getter;
import mg.grh.model.achat.DaLigne;

import java.math.BigDecimal;

/** Ligne de DA à remettre au département par le magasinier (sortie / distribution interne). */
@Getter @AllArgsConstructor
public class LigneDistribution {
    private final DaLigne ligne;
    private final BigDecimal dejaDistribue;
    private final BigDecimal aServir;
    private final BigDecimal stockDisponible;
    private final BigDecimal distribuable;
}
