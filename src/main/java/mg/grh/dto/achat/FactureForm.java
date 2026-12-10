package mg.grh.dto.achat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Étape 13 : saisie de la facture officielle reçue du fournisseur (le PDF original est joint). */
@Getter @Setter @NoArgsConstructor
public class FactureForm {
    private Long bcId;
    private String numeroFacture;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate dateFacture = LocalDate.now();
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate dateEcheance;
    private List<Ligne> lignes = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Ligne {
        private Long bcLigneId;
        private BigDecimal quantiteFacturee;
        private BigDecimal prixUnitaire;
        private BigDecimal tauxTva;
    }
}
