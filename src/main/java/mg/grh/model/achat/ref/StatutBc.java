package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Statut d'un bon de commande (table ref_bon_commande_statut). */
@Entity
@Table(name = "ref_bon_commande_statut")
@Getter
@Setter
public class StatutBc extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut")
    private Long id;
}
