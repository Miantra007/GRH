package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
@Entity @Table(name="statut_bc") @Getter @Setter @NoArgsConstructor
public class StatutBc { @Id @Column(name="id_statut_bc") private Integer id; @Column(nullable=false,unique=true) private String libelle; }
