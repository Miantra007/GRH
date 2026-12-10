package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Solution proposée par le fournisseur (table ref_reponse_reclamation_solution_proposee). */
@Entity
@Table(name = "ref_reponse_reclamation_solution_proposee")
@Getter
@Setter
public class SolutionProposee extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_solution_proposee")
    private Long id;
}
