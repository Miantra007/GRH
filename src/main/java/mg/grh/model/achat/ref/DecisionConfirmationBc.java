package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Réponse du fournisseur à un bon de commande (table ref_confirmation_commande_decision). */
@Entity
@Table(name = "ref_confirmation_commande_decision")
@Getter
@Setter
public class DecisionConfirmationBc extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_decision")
    private Long id;
}
