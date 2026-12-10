package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
/** Module 8 : A_PAYER, PARTIELLEMENT_PAYEE, SOLDEE. Porté par la facture dès le module 7. */
@Entity @Table(name="statut_paiement") @Getter @Setter @NoArgsConstructor
public class StatutPaiement { @Id @Column(name="id_statut_paiement") private Integer id; @Column(nullable=false,unique=true) private String libelle; }
