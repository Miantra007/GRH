package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Responsable;
import java.math.BigDecimal;
import java.time.LocalDate;
@Entity @Table(name="parametre_consultation") @Getter @Setter @NoArgsConstructor
public class ParametreConsultation {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_parametre") private Integer id;
 @Column(name="nb_min_fournisseurs", nullable=false) private Integer nbMinFournisseurs;
 @Column(name="seuil_ecart_prix_pct", nullable=false) private BigDecimal seuilEcartPrixPct;
 @Column(name="seuil_ecart_delai_livraison_j", nullable=false) private Integer seuilEcartDelaiLivraisonJ;
 @Column(name="seuil_ecart_delai_paiement_j", nullable=false) private Integer seuilEcartDelaiPaiementJ;
 @Column(name="date_effet", nullable=false) private LocalDate dateEffet;
 @ManyToOne @JoinColumn(name="id_responsable") private Responsable responsable;
}
