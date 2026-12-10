package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import java.time.LocalDate;
/** Module 6 (6.1) : bon de livraison remis par le livreur à l'arrivée. */
@Entity @Table(name="bon_livraison") @Getter @Setter @NoArgsConstructor
public class BonLivraison {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_bl") private Integer id;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc",nullable=false) private BonCommande bonCommande;
 @Column(name="numero_bl_fournisseur",nullable=false) private String numeroBlFournisseur;
 @Column(name="date_livraison",nullable=false) private LocalDate dateLivraison;
 @Column(name="nom_livreur") private String nomLivreur;
}
