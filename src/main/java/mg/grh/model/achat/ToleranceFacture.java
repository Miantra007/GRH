package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import mg.grh.model.Responsable;
import java.math.BigDecimal; import java.time.LocalDate;
/** 7.3 : tolérances de prix et de quantité du rapprochement ; la ligne la plus récente fait foi. */
@Entity @Table(name="tolerance_facture") @Getter @Setter @NoArgsConstructor
public class ToleranceFacture {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_tolerance") private Integer id;
 @Column(name="tolerance_prix_pct",nullable=false) private BigDecimal tolerancePrixPct=BigDecimal.ZERO;
 @Column(name="tolerance_qte_pct",nullable=false) private BigDecimal toleranceQtePct=BigDecimal.ZERO;
 @Column(name="date_effet",nullable=false) private LocalDate dateEffet;
 @ManyToOne @JoinColumn(name="id_responsable") private Responsable responsable;
}
