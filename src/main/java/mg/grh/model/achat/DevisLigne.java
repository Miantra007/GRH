package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Departement;
import mg.grh.model.Responsable;
import mg.grh.model.achat.ref.*;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Ligne de devis rattachée à la ligne de DA (table devis_ligne). */
@Entity @Table(name = "devis_ligne") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class DevisLigne {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_devis_ligne") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_devis", nullable = false) private DevisFournisseur devis;
    @ManyToOne(optional = false) @JoinColumn(name = "id_da_ligne", nullable = false) private DaLigne daLigne;
    @Column(nullable = false) private BigDecimal quantite;
    @Column(name = "prix_unitaire", nullable = false) private BigDecimal prixUnitaire;
    @Column(name = "taux_tva", nullable = false) private BigDecimal tauxTva = BigDecimal.ZERO;

    public BigDecimal getMontantHt() { return quantite.multiply(prixUnitaire).setScale(2, RoundingMode.HALF_UP); }
    public BigDecimal getMontantTva() { return getMontantHt().multiply(tauxTva).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP); }
}
