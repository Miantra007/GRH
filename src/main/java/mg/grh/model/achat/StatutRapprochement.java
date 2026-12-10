package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
/** Module 7 : A_RAPPROCHER, CONFORME, BLOQUEE, EXCEPTION. */
@Entity @Table(name="statut_rapprochement") @Getter @Setter @NoArgsConstructor
public class StatutRapprochement { @Id @Column(name="id_statut_rapprochement") private Integer id; @Column(nullable=false,unique=true) private String libelle; }
