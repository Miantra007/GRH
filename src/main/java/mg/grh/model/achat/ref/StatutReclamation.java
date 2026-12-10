package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Statut d'une réclamation (table ref_reclamation_statut). */
@Entity
@Table(name = "ref_reclamation_statut")
@Getter
@Setter
public class StatutReclamation extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut")
    private Long id;
}
