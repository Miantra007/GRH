package mg.grh.dto.achat;

import lombok.Getter;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Étape 14 : un paiement peut régler plusieurs factures d'un même fournisseur, partiellement ou totalement. */
@Getter @Setter
public class PaiementForm {
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate datePaiement = LocalDate.now();
    private Long idModePaiement;
    private String reference;
    private List<AffectationPaiementForm> affectations = new ArrayList<>();
}
