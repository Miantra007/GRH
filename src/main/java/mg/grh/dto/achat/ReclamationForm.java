package mg.grh.dto.achat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Étape 11 : réclamation créée depuis une ligne de bon de réception. */
@Getter @Setter @NoArgsConstructor
public class ReclamationForm {
    private Long brLigneId;
    private Long typeId;
    private BigDecimal quantite;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate dateConstatation = LocalDate.now();
    private String description;
    private Long solutionId;
    /** MAGASIN : articles encore en stock ; DEPARTEMENT : déjà remis au département (retour au magasin). */
    private String localisation = "MAGASIN";
}
