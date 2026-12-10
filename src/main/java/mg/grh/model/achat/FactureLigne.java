package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import java.math.BigDecimal;
/** Module 7 : ligne de facture, rattachée à la ligne de BC qu'elle facture. Taux de TVA figé (7.6). */
@Entity @Table(name="facture_ligne") @Getter @Setter @NoArgsConstructor
public class FactureLigne {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_facture_ligne") private Integer id;
 @ManyToOne(optional=false) @JoinColumn(name="id_facture",nullable=false) private FactureFournisseur facture;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc",nullable=false) private BonCommande bonCommande;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc_ligne",nullable=false) private BcLigne bcLigne;
 @Column(name="quantite_facturee",nullable=false) private BigDecimal quantiteFacturee;
 @Column(name="prix_unitaire",nullable=false) private BigDecimal prixUnitaire;
 @ManyToOne(optional=false) @JoinColumn(name="id_taux_tva",nullable=false) private TauxTva tauxTva;
 @Column(name="taux_tva_applique",nullable=false) private BigDecimal tauxTvaApplique;
 public BigDecimal getMontantHt(){return quantiteFacturee.multiply(prixUnitaire);}
}
