package mg.grh.dto.achat;
import lombok.Getter; import lombok.Setter;
import java.math.BigDecimal; import java.time.LocalDate; import java.util.ArrayList; import java.util.List;
/**
 * Module 6 : saisie d'un bon de livraison et du bon de réception qui lui correspond.
 * Une seule saisie porte le BL (6.1) et les quantités contrôlées ligne par ligne (5.2, 6.2).
 */
@Getter @Setter
public class ReceptionForm {
 private String numeroBl;
 private LocalDate dateLivraison;
 private String nomLivreur;
 private List<Ligne> lignes=new ArrayList<>();
 @Getter @Setter public static class Ligne {
  private Integer bcLigneId;
  private BigDecimal qteRecue;
  private BigDecimal qteAcceptee;
  private BigDecimal qteRefusee;
  private BigDecimal qteQuarantaine;
  private String commentaire;
 }
}
