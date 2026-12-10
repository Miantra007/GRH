package mg.grh.dto.achat;

import lombok.AllArgsConstructor;
import lombok.Getter;
import mg.grh.model.achat.DaLigne;

import java.math.BigDecimal;

/** Ligne de DA mise en consultation : seule la quantité restant à commander est demandée aux fournisseurs. */
@Getter @AllArgsConstructor
public class LigneAConsulter {
    private final DaLigne ligne;
    private final BigDecimal quantite;
}
