package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
/** Module 5/6 : statut d'un bon de réception (BROUILLON, VALIDE, ANNULE). */
@Entity @Table(name="statut_br") @Getter @Setter @NoArgsConstructor
public class StatutBr { @Id @Column(name="id_statut_br") private Integer id; @Column(nullable=false,unique=true) private String libelle; }
