package mg.grh.dto.achat;

import lombok.Getter;
import lombok.Setter;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter @Setter
public class ParametresApprobationForm {
    private Boolean cumulatif;
    private List<Niveau> niveaux = new ArrayList<>();
    @Getter @Setter public static class Niveau {
        private Integer niveau;
        private String libelle;
        private BigDecimal montantMax;
    }
}
