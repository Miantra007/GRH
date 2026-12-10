package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Statut d'un surplus de réception (table ref_surplus_reception_statut). */
@Entity
@Table(name = "ref_surplus_reception_statut")
@Getter
@Setter
public class StatutSurplus extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut")
    private Long id;
}
