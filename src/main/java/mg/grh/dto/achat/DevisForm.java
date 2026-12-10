package mg.grh.dto.achat;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Étape 4 : devis / pro forma d'un fournisseur (retranscrit par le Directeur Achat ou déposé sur le portail). */
@Getter @Setter @NoArgsConstructor
public class DevisForm {
    private String numeroDevis;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate dateDevis = LocalDate.now();
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) private LocalDate dateValidite;
    private Integer delaiLivraisonJours;
    private Integer delaiPaiementJours;
    private BigDecimal fraisLivraison = BigDecimal.ZERO;
    private String conditions;
    private List<Ligne> lignes = new ArrayList<>();

    @Getter @Setter @NoArgsConstructor
    public static class Ligne {
        private Long daLigneId;
        private BigDecimal prixUnitaire;
        private BigDecimal tauxTva = BigDecimal.valueOf(20);
    }
}
