package mg.grh.dto.achat;
import lombok.Getter; import lombok.Setter;
import java.math.BigDecimal; import java.time.LocalDate; import java.util.ArrayList; import java.util.List;
/** 7.1 : enregistrement d'une facture fournisseur rattachée à un BC. */
@Getter @Setter
public class FactureForm {
 private Integer bcId;
 private String numeroFacture;
 private LocalDate dateFacture;
 private LocalDate dateEcheance;
 private List<Ligne> lignes=new ArrayList<>();
 @Getter @Setter public static class Ligne {
  private Integer bcLigneId;
  private boolean facturee;
  private BigDecimal quantiteFacturee;
  private BigDecimal prixUnitaire;
  private Integer tauxTvaId;
 }
}
