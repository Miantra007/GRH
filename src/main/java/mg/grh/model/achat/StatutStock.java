package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
@Entity @Table(name="statut_stock") @Getter @Setter @NoArgsConstructor
public class StatutStock { @Id @Column(name="id_statut_stock") private Integer id; private String libelle; }
