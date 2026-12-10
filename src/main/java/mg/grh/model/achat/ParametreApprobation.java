package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;

@Entity @Table(name = "parametre_approbation")
@Getter @Setter @NoArgsConstructor
public class ParametreApprobation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_parametre_approbation") private Integer id;
    @Column(nullable = false) private Boolean cumulatif = true;
    @Column(name = "date_effet", nullable = false) private LocalDate dateEffet;
}
