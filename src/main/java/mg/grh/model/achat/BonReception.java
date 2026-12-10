package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import mg.grh.model.Responsable;
import java.time.LocalDate; import java.time.LocalDateTime; import java.util.ArrayList; import java.util.List;
/**
 * Modules 5 et 6 : bon de réception rattaché au BL du même BC.
 * Le BL vaut bon de réception sur la qualité et la quantité (règle du module 6) :
 * chaque nouvelle livraison donne un nouveau BR sur la même ligne de commande (6.4).
 */
@Entity @Table(name="bon_reception") @Getter @Setter @NoArgsConstructor
public class BonReception {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_br") private Integer id;
 @Column(nullable=false,unique=true) private String numero;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc",nullable=false) private BonCommande bonCommande;
 @OneToOne @JoinColumn(name="id_bl",unique=true) private BonLivraison bonLivraison;
 @ManyToOne(optional=false) @JoinColumn(name="id_magasinier",nullable=false) private Responsable magasinier;
 @Column(name="date_reception",nullable=false) private LocalDate dateReception;
 @ManyToOne(optional=false) @JoinColumn(name="id_statut_br",nullable=false) private StatutBr statutBr;
 @Column(name="date_validation") private LocalDateTime dateValidation;
 @OneToMany(mappedBy="bonReception",cascade=CascadeType.ALL,orphanRemoval=true) @OrderBy("id ASC") private List<BrLigne> lignes=new ArrayList<>();
 public boolean estBrouillon(){return statutBr!=null&&"BROUILLON".equals(statutBr.getLibelle());}
 public boolean estValide(){return statutBr!=null&&"VALIDE".equals(statutBr.getLibelle());}
}
