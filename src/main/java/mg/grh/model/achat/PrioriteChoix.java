package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
@Entity @Table(name = "priorite_choix") @Getter @Setter @NoArgsConstructor
public class PrioriteChoix { @Id @Column(name = "id_priorite_choix") private Integer id; @Column(nullable = false) private String libelle; }
