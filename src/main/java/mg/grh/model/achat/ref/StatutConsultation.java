package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Statut d'une consultation fournisseurs (table ref_consultation_statut). */
@Entity
@Table(name = "ref_consultation_statut")
@Getter
@Setter
public class StatutConsultation extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut")
    private Long id;
}
