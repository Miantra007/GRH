package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Mode de paiement (table ref_paiement_mode_paiement). */
@Entity
@Table(name = "ref_paiement_mode_paiement")
@Getter
@Setter
public class ModePaiement extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_mode_paiement")
    private Long id;
}
