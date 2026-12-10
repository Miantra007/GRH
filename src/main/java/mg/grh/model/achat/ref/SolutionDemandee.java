package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Solution demandée dans une réclamation (table ref_reclamation_solution_demandee). */
@Entity
@Table(name = "ref_reclamation_solution_demandee")
@Getter
@Setter
public class SolutionDemandee extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solution_demandee")
    private Long id;
}
