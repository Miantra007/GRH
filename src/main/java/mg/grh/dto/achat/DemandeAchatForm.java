package mg.grh.dto.achat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter @Setter @NoArgsConstructor
public class DemandeAchatForm {
    private Integer typeDemandeId;
    private Integer departementId;
    private Integer centreCoutId;
    private String justification;
    private LocalDate dateSouhaitee;
    private List<Ligne> lignes = new ArrayList<>();
    @Getter @Setter @NoArgsConstructor
    public static class Ligne { private Integer articleId; private BigDecimal quantite; private String commentaire; }
}
