package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
@Entity @Table(name="type_mouvement") @Getter @Setter @NoArgsConstructor
public class TypeMouvement { @Id @Column(name="id_type_mouvement") private Integer id; private String libelle; }
