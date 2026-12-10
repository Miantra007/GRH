package mg.grh.dto.achat;
import lombok.Getter;
import mg.grh.model.achat.FactureLigne;
import java.math.BigDecimal;
/**
 * 7.2 : comparaison d'une ligne sur les 3 pièces.
 * BC (commande demandée) + réception acceptée (commande arrivée) + facture, ligne par ligne.
 */
@Getter
public class LigneRapprochement {
 private final FactureLigne ligneFacture;
 private final BigDecimal qteCommandee;
 private final BigDecimal qteAcceptee;
 private final BigDecimal qteDejaFacturee;
 private final BigDecimal qteFacturable;
 private final BigDecimal qteFacturee;
 private final BigDecimal prixBc;
 private final BigDecimal ecartQte;
 private final BigDecimal ecartPrix;
 private final BigDecimal ecartPrixPct;
 private final boolean alerteQte;
 private final boolean alertePrix;
 private final BigDecimal montantHt;
 private final BigDecimal montantTva;
 private final BigDecimal montantBloqueHt;
 private final String motif;

 public LigneRapprochement(FactureLigne ligneFacture,BigDecimal qteCommandee,BigDecimal qteAcceptee,BigDecimal qteDejaFacturee,
         BigDecimal qteFacturable,BigDecimal prixBc,BigDecimal ecartQte,BigDecimal ecartPrix,BigDecimal ecartPrixPct,
         boolean alerteQte,boolean alertePrix,BigDecimal montantHt,BigDecimal montantTva,BigDecimal montantBloqueHt,String motif) {
  this.ligneFacture=ligneFacture; this.qteCommandee=qteCommandee; this.qteAcceptee=qteAcceptee; this.qteDejaFacturee=qteDejaFacturee;
  this.qteFacturable=qteFacturable; this.qteFacturee=ligneFacture.getQuantiteFacturee(); this.prixBc=prixBc;
  this.ecartQte=ecartQte; this.ecartPrix=ecartPrix; this.ecartPrixPct=ecartPrixPct; this.alerteQte=alerteQte; this.alertePrix=alertePrix;
  this.montantHt=montantHt; this.montantTva=montantTva; this.montantBloqueHt=montantBloqueHt; this.motif=motif;
 }
 public boolean estConforme() { return !alerteQte&&!alertePrix; }
}
