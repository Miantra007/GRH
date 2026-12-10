package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import java.math.BigDecimal; import java.time.LocalDate;
@Entity @Table(name="taux_tva") @Getter @Setter @NoArgsConstructor
public class TauxTva {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_taux_tva") private Integer id;
 @Column(nullable=false) private String libelle;
 @Column(nullable=false) private BigDecimal taux;
 @Column(name="date_debut",nullable=false) private LocalDate dateDebut;
 @Column(name="date_fin") private LocalDate dateFin;
}
