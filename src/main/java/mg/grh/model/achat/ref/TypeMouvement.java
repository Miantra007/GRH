package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Type de mouvement de stock (table ref_mouvement_stock_type_mouvement). */
@Entity
@Table(name = "ref_mouvement_stock_type_mouvement")
@Getter
@Setter
public class TypeMouvement extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_type_mouvement")
    private Long id;
}
