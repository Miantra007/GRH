package mg.grh.dto.achat;
import lombok.Getter;
import java.math.BigDecimal; import java.util.List;
/**
 * 7.2, 7.3, 7.6 : résultat du rapprochement à 3 pièces d'une facture.
 * Les montants HT / TVA / TTC portent sur la part facturable ; la part hors tolérance est bloquée (7.4).
 */
@Getter
public class ResultatRapprochement {
 private final List<LigneRapprochement> lignes;
 private final BigDecimal montantHt;
 private final BigDecimal montantTva;
 private final BigDecimal montantTtc;
 private final BigDecimal montantFactureHt;
 private final BigDecimal montantBloqueHt;
 private final BigDecimal tolerancePrixPct;
 private final BigDecimal toleranceQtePct;
 private final boolean conforme;
 private final String motifBlocage;

 public ResultatRapprochement(List<LigneRapprochement> lignes,BigDecimal montantHt,BigDecimal montantTva,BigDecimal montantTtc,
         BigDecimal montantFactureHt,BigDecimal montantBloqueHt,BigDecimal tolerancePrixPct,BigDecimal toleranceQtePct,
         boolean conforme,String motifBlocage) {
  this.lignes=lignes; this.montantHt=montantHt; this.montantTva=montantTva; this.montantTtc=montantTtc;
  this.montantFactureHt=montantFactureHt; this.montantBloqueHt=montantBloqueHt;
  this.tolerancePrixPct=tolerancePrixPct; this.toleranceQtePct=toleranceQtePct; this.conforme=conforme; this.motifBlocage=motifBlocage;
 }
}
