package mg.grh.dto.achat;

import lombok.AllArgsConstructor;
import lombok.Getter;
import mg.grh.model.achat.DaLigne;

import java.math.BigDecimal;

/** Étape 3 : état du stock pour une ligne de DA (ex. 15 demandées, 6 en stock : 6 servies, 9 à acheter). */
@Getter @AllArgsConstructor
public class LigneStock {
    private final DaLigne ligne;
    private final BigDecimal stockDisponible;
    private final BigDecimal stockReserve;
    private final BigDecimal stockLibre;
    private final BigDecimal quantiteServie;
    private final BigDecimal quantiteAAcheter;
}
