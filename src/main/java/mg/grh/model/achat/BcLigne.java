package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
@Entity @Table(name="bc_ligne") @Getter @Setter @NoArgsConstructor
public class BcLigne {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_bc_ligne") private Integer id;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc",nullable=false) private BonCommande bonCommande;
 @OneToOne(optional=false) @JoinColumn(name="id_da_ligne",nullable=false,unique=true) private DaLigne daLigne;
 @ManyToOne(optional=false) @JoinColumn(name="id_article",nullable=false) private Article article;
 @Column(name="ligne_close",nullable=false) private Boolean ligneClose=false;
}
