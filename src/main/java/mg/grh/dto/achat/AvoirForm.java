package mg.grh.dto.achat;

import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Avoir fournisseur : déduit du montant dû, éventuellement lié à une réclamation. */
@Getter @Setter
public class AvoirForm {
    private String numeroAvoir;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate dateAvoir = LocalDate.now();
    private BigDecimal montantHt;
    private BigDecimal tauxTva = BigDecimal.valueOf(20);
    private String motif;
    private Long reclamationId;
}
