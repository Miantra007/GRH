package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
@Entity @Table(name="statut_bc_version") @Getter @Setter @NoArgsConstructor
public class StatutBcVersion { @Id @Column(name="id_statut_bc_version") private Integer id; @Column(nullable=false,unique=true) private String libelle; }
