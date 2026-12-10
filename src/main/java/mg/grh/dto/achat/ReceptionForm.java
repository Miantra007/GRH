package mg.grh.dto.achat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Étape 8 : saisie du BL fournisseur et du bon de réception interne (quantités contrôlées ligne par ligne). */
@Getter @Setter @NoArgsConstructor
public class ReceptionForm {
    private String numeroBl;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate dateLivraison = LocalDate.now();
    private String nomLivreur;
    /** Réclamation dont cette livraison est le remplacement (facultatif). */
    private Long reclamationId;
    private List<Ligne> lignes = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Ligne {
        private Long bcLigneId;
        private BigDecimal quantiteRecue = BigDecimal.ZERO;
        private BigDecimal quantiteAcceptee = BigDecimal.ZERO;
        private BigDecimal quantiteRefusee = BigDecimal.ZERO;
        private BigDecimal quantiteQuarantaine = BigDecimal.ZERO;
        private String commentaire;
    }
}
