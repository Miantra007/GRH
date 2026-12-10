package mg.grh.dto.achat;
import lombok.Getter;
import mg.grh.model.achat.BcLigne;
import mg.grh.model.achat.TauxTva;
import java.math.BigDecimal;
/** Module 7 : ligne de BC proposée à la saisie d'une facture, avec la quantité encore facturable. */
@Getter
public class LigneFacturable {
 private final BcLigne ligne;
 private final BigDecimal qteCommandee;
 private final BigDecimal qteAcceptee;
 private final BigDecimal qteDejaFacturee;
 private final BigDecimal qteFacturable;
 private final BigDecimal prixBc;
 private final TauxTva tauxTva;

 public LigneFacturable(BcLigne ligne,BigDecimal qteCommandee,BigDecimal qteAcceptee,BigDecimal qteDejaFacturee,
         BigDecimal prixBc,TauxTva tauxTva) {
  this.ligne=ligne; this.qteCommandee=qteCommandee; this.qteAcceptee=qteAcceptee; this.qteDejaFacturee=qteDejaFacturee;
  this.qteFacturable=qteAcceptee.subtract(qteDejaFacturee).max(BigDecimal.ZERO);
  this.prixBc=prixBc; this.tauxTva=tauxTva;
 }
}
