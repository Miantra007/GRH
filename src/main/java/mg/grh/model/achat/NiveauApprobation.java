package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Role;
import java.math.BigDecimal;

@Entity @Table(name = "niveau_approbation")
@Getter @Setter @NoArgsConstructor
public class NiveauApprobation {
    @Id @Column(name = "niveau") private Integer niveau;
    @Column(nullable = false) private String libelle;
    @Column(name = "montant_max") private BigDecimal montantMax;
    @ManyToOne @JoinColumn(name = "id_role") private Role role;
}
