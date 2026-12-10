package mg.grh.dto.achat;

import java.math.BigDecimal;

public class AffectationPaiementForm {
    private Integer idFacture;
    private BigDecimal montant;

    public Integer getIdFacture() { return idFacture; }
    public void setIdFacture(Integer idFacture) { this.idFacture = idFacture; }
    public BigDecimal getMontant() { return montant; }
    public void setMontant(BigDecimal montant) { this.montant = montant; }
}
