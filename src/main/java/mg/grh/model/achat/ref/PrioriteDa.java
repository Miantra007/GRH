package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Priorité d'une demande d'achat (table ref_demande_achat_priorite). */
@Entity
@Table(name = "ref_demande_achat_priorite")
@Getter
@Setter
public class PrioriteDa extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_priorite")
    private Long id;
}
