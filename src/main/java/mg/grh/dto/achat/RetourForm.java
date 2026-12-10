package mg.grh.dto.achat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/** Étape 12 : bon de retour fournisseur (depuis une réclamation ou une quantité en quarantaine). */
@Getter @Setter @NoArgsConstructor
public class RetourForm {
    private Long reclamationId;
    private Long brLigneId;
    private BigDecimal quantite;
    private Long motifId;
    private String commentaire;
}
