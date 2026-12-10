package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Décision du directeur sur une DA (table ref_validation_da_decision). */
@Entity
@Table(name = "ref_validation_da_decision")
@Getter
@Setter
public class DecisionValidationDa extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_decision")
    private Long id;
}
