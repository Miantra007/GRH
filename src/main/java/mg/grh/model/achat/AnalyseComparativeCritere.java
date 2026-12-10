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

/** Photographie de la pondération et du seuil appliqués (table analyse_comparative_critere). */
@Entity @Table(name = "analyse_comparative_critere") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class AnalyseComparativeCritere {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_analyse_critere") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_analyse", nullable = false) private AnalyseComparative analyse;
    @Column(name = "code_critere", nullable = false) private String codeCritere;
    @Column(name = "poids_applique", nullable = false) private BigDecimal poidsApplique;
    @Column(name = "seuil_applique") private BigDecimal seuilApplique;
    @ManyToOne @JoinColumn(name = "id_unite") private UniteSeuil unite;
    @Column(name = "valeur_reference") private BigDecimal valeurReference;
}
