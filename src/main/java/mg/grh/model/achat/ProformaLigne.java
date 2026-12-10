package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
@Entity @Table(name="proforma_ligne") @Getter @Setter @NoArgsConstructor
public class ProformaLigne {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_proforma_ligne") private Integer id;
 @ManyToOne @JoinColumn(name="id_proforma", nullable=false) private Proforma proforma;
 @ManyToOne @JoinColumn(name="id_da", nullable=false) private DemandeAchat demandeAchat;
 @ManyToOne @JoinColumn(name="id_da_ligne", nullable=false) private DaLigne daLigne;
 @Column(nullable=false) private BigDecimal quantite;
 @Column(name="prix_unitaire", nullable=false) private BigDecimal prixUnitaire;
}
