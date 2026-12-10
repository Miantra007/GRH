package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Type de réclamation (table ref_reclamation_type_reclamation). */
@Entity
@Table(name = "ref_reclamation_type_reclamation")
@Getter
@Setter
public class TypeReclamation extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_type_reclamation")
    private Long id;
}
