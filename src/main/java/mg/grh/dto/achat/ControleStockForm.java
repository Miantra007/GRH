package mg.grh.dto.achat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Étape 3 : quantité servie par le stock pour chaque ligne de la DA. */
@Getter @Setter @NoArgsConstructor
public class ControleStockForm {
    private List<Ligne> lignes = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Ligne {
        private Long daLigneId;
        private BigDecimal quantiteServie;
    }
}
