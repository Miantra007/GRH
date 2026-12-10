package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Statut d'une demande d'achat (table ref_demande_achat_statut). */
@Entity
@Table(name = "ref_demande_achat_statut")
@Getter
@Setter
public class StatutDa extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut")
    private Long id;
}
