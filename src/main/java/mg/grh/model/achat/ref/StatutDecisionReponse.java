package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Suite donnée à la réponse du fournisseur (table ref_reponse_reclamation_statut_decision). */
@Entity
@Table(name = "ref_reponse_reclamation_statut_decision")
@Getter
@Setter
public class StatutDecisionReponse extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut_decision")
    private Long id;
}
