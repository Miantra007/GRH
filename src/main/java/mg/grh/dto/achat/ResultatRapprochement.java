package mg.grh.dto.achat;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;
import java.util.List;

/** Résultat global du rapprochement d'une facture (avoirs inclus). */
@Getter @AllArgsConstructor
public class ResultatRapprochement {
    private final List<LigneRapprochement> lignes;
    private final BigDecimal montantTtc;
    private final BigDecimal montantConteste;
    private final BigDecimal avoirsTtc;
    private final boolean conforme;
    private final String motifBlocage;
}
