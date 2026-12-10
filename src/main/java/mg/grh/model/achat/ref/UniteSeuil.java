package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Unité d'un seuil de tolérance (table ref_seuil_critere_unite). */
@Entity
@Table(name = "ref_seuil_critere_unite")
@Getter
@Setter
public class UniteSeuil extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_unite")
    private Long id;
}
