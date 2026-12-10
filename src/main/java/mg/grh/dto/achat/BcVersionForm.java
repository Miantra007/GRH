package mg.grh.dto.achat;
import lombok.Getter; import lombok.Setter; import java.math.BigDecimal; import java.util.ArrayList; import java.util.List;
@Getter @Setter
public class BcVersionForm {
 private String motif;
 private String conditions;
 private List<Ligne> lignes=new ArrayList<>();
 @Getter @Setter public static class Ligne {
  private Integer bcLigneId;
  private BigDecimal quantite;
  private BigDecimal prixUnitaire;
  private Integer tauxTvaId;
 }
}
