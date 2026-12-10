package mg.grh.dto.achat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Étape 7 : modification d'un BC en brouillon (après un envoi, elle constitue un avenant tracé). */
@Getter @Setter @NoArgsConstructor
public class BonCommandeForm {
    private Integer delaiLivraisonJours;
    private Integer delaiPaiementJours;
    private String conditions;
    private String motifAvenant;
    private List<Ligne> lignes = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Ligne {
        private Long bcLigneId;
        private BigDecimal quantite;
        private BigDecimal prixUnitaire;
        private BigDecimal tauxTva;
    }
}
