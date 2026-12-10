package mg.grh.dto.achat;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter @Setter
public class AvoirForm {
    private String numero;
    private BigDecimal montantHt;
    private Integer tauxTvaId;
    private LocalDate dateAvoir = LocalDate.now();
    private String motif;
}
