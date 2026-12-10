package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "statut_da")
@Getter @Setter @NoArgsConstructor
public class StatutDa {
    @Id @Column(name = "id_statut_da")
    private Integer id;
    @Column(nullable = false, unique = true)
    private String libelle;
}
