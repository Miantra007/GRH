package mg.grh.dto.achat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

public class PaiementForm {
    private LocalDate datePaiement = LocalDate.now();
    private Integer idModePaiement;
    private String reference;
    private List<AffectationPaiementForm> affectations = new ArrayList<>();

    public LocalDate getDatePaiement() { return datePaiement; }
    public void setDatePaiement(LocalDate datePaiement) { this.datePaiement = datePaiement; }
    public Integer getIdModePaiement() { return idModePaiement; }
    public void setIdModePaiement(Integer idModePaiement) { this.idModePaiement = idModePaiement; }
    public String getReference() { return reference; }
    public void setReference(String reference) { this.reference = reference; }
    public List<AffectationPaiementForm> getAffectations() { return affectations; }
    public void setAffectations(List<AffectationPaiementForm> affectations) { this.affectations = affectations; }
}
