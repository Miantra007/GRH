package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "unite_mesure")
@Getter @Setter @NoArgsConstructor
public class UniteMesure {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_unite") private Integer id;
    private String code;
    private String libelle;
}
