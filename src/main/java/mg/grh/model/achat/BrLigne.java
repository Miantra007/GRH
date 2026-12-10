package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import java.math.BigDecimal;
/** 5.2 : quantités reçue / acceptée / refusée / en quarantaine (lot 40) d'une ligne de BC. */
@Entity @Table(name="br_ligne") @Getter @Setter @NoArgsConstructor
public class BrLigne {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_br_ligne") private Integer id;
 @ManyToOne(optional=false) @JoinColumn(name="id_br",nullable=false) private BonReception bonReception;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc",nullable=false) private BonCommande bonCommande;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc_ligne",nullable=false) private BcLigne bcLigne;
 @Column(name="qte_recue",nullable=false) private BigDecimal qteRecue=BigDecimal.ZERO;
 @Column(name="qte_acceptee",nullable=false) private BigDecimal qteAcceptee=BigDecimal.ZERO;
 @Column(name="qte_refusee",nullable=false) private BigDecimal qteRefusee=BigDecimal.ZERO;
 @Column(name="qte_quarantaine",nullable=false) private BigDecimal qteQuarantaine=BigDecimal.ZERO;
 private String commentaire;
}
