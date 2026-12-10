package mg.grh.dto.achat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Étape 1 : saisie d'une demande d'achat par le responsable du département. */
@Getter @Setter @NoArgsConstructor
public class DemandeAchatForm {
    private Integer departementId;
    private Long centreCoutId;
    private Long prioriteId;
    private String justification;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate dateSouhaitee;
    private List<Ligne> lignes = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Ligne {
        private Long articleId;
        private BigDecimal quantite;
        private String specification;
    }
}
