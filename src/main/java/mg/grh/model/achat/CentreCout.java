package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Departement;

@Entity
@Table(name = "centre_cout")
@Getter @Setter @NoArgsConstructor
public class CentreCout {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_centre_cout") private Integer id;
    private String code;
    private String libelle;
    @ManyToOne @JoinColumn(name = "id_dept")
    private Departement departement;
}
