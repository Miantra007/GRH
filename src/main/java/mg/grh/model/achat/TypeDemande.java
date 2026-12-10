package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "type_demande")
@Getter @Setter @NoArgsConstructor
public class TypeDemande {
    @Id @Column(name = "id_type_demande")
    private Integer id;
    @Column(nullable = false, unique = true)
    private String libelle;
}
