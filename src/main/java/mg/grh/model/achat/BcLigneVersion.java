package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import java.math.BigDecimal;
@Entity @Table(name="bc_ligne_version") @IdClass(BcLigneVersionId.class) @Getter @Setter @NoArgsConstructor
public class BcLigneVersion {
 @Id @ManyToOne(optional=false) @JoinColumn(name="id_bc_version",nullable=false) private BcVersion version;
 @Id @ManyToOne(optional=false) @JoinColumn(name="id_bc_ligne",nullable=false) private BcLigne ligne;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc",nullable=false) private BonCommande bonCommande;
 @Column(nullable=false) private BigDecimal quantite;
 @Column(name="prix_unitaire",nullable=false) private BigDecimal prixUnitaire;
 @ManyToOne(optional=false) @JoinColumn(name="id_taux_tva",nullable=false) private TauxTva tauxTva;
 @Column(name="taux_tva_applique",nullable=false) private BigDecimal tauxTvaApplique;
}
