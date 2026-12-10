package mg.grh.dto.achat;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
@Getter @Setter @NoArgsConstructor
public class ProformaForm {
 private Integer fournisseurId; private String numeroProforma; private LocalDate dateProforma; private Integer delaiLivraisonJours; private Integer delaiPaiementJours;
 private List<Ligne> lignes = new ArrayList<>();
 @Getter @Setter @NoArgsConstructor public static class Ligne { private Integer daLigneId; private BigDecimal prixUnitaire; }
}
