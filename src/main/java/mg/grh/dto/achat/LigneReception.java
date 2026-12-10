package mg.grh.dto.achat;
import lombok.Getter;
import mg.grh.model.achat.BcLigne;
import java.math.BigDecimal;
/**
 * Module 6 : état d'une ligne de BC vis-à-vis des livraisons.
 * RAL (reste à livrer) = quantité commandée − quantité réceptionnée (acceptée).
 */
@Getter
public class LigneReception {
 private final BcLigne ligne;
 private final BigDecimal qteCommandee;
 private final BigDecimal qteRecue;
 private final BigDecimal qteAcceptee;
 private final BigDecimal ral;

 public LigneReception(BcLigne ligne,BigDecimal qteCommandee,BigDecimal qteRecue,BigDecimal qteAcceptee) {
  this.ligne=ligne; this.qteCommandee=qteCommandee; this.qteRecue=qteRecue; this.qteAcceptee=qteAcceptee;
  this.ral=qteCommandee.subtract(qteAcceptee).max(BigDecimal.ZERO);
 }
 /** Vrai quand la ligne est soldée : le cumul accepté atteint la quantité commandée (5.7). */
 public boolean estSoldee() { return ral.signum()==0; }
 /** Vrai si le fournisseur a livré plus que commandé : surplus à arbitrer par l'achat (5.3). */
 public boolean aSurplus() { return qteAcceptee.compareTo(qteCommandee)>0; }
 public boolean estClose() { return Boolean.TRUE.equals(ligne.getLigneClose()); }
}
