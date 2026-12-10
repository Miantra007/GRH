package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Responsable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
@Entity @Table(name="mouvement_stock") @Getter @Setter @NoArgsConstructor
public class MouvementStock {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_mouvement") private Integer id;
 @ManyToOne @JoinColumn(name="id_article", nullable=false) private Article article;
 @ManyToOne @JoinColumn(name="id_type_mouvement", nullable=false) private TypeMouvement typeMouvement;
 @ManyToOne @JoinColumn(name="id_statut_stock", nullable=false) private StatutStock statutStock;
 @Column(nullable=false) private BigDecimal quantite;
 @ManyToOne @JoinColumn(name="id_br_ligne") private BrLigne brLigne;
 @ManyToOne @JoinColumn(name="id_da_ligne") private DaLigne daLigne;
 @ManyToOne @JoinColumn(name="id_responsable") private Responsable responsable;
 /** Département vers lequel le stock est dispatché (module 2). Nul pour les autres mouvements. */
 @ManyToOne @JoinColumn(name="id_dept_destination") private mg.grh.model.Departement departementDestination;
 @Column(name="date_mouvement", nullable=false) private LocalDateTime dateMouvement;
 private String commentaire;
}
