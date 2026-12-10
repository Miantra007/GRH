package mg.grh.dto.achat;
import lombok.Getter;
import mg.grh.model.achat.Proforma;
import java.math.BigDecimal;
@Getter
public class ComparaisonProforma {
 private final Proforma proforma; private final BigDecimal total; private final BigDecimal ecartPrix; private final BigDecimal ecartPrixPct;
 private final int ecartLivraison; private final int ecartPaiement; private final boolean alertePrix; private final boolean alerteLivraison; private final boolean alertePaiement;
 public ComparaisonProforma(Proforma p, BigDecimal total, BigDecimal ePrix, BigDecimal ePrixPct, int eLivraison, int ePaiement, boolean aPrix, boolean aLivraison, boolean aPaiement) { this.proforma=p; this.total=total; this.ecartPrix=ePrix; this.ecartPrixPct=ePrixPct; this.ecartLivraison=eLivraison; this.ecartPaiement=ePaiement; this.alertePrix=aPrix; this.alerteLivraison=aLivraison; this.alertePaiement=aPaiement; }
}
