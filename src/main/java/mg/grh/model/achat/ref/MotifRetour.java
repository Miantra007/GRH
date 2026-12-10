package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Motif d'une ligne de retour (table ref_bon_retour_ligne_motif). */
@Entity
@Table(name = "ref_bon_retour_ligne_motif")
@Getter
@Setter
public class MotifRetour extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_motif")
    private Long id;
}
