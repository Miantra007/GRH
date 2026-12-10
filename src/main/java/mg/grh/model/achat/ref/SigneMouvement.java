package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Sens d'un mouvement de stock (+1 / -1) (table ref_mouvement_stock_signe). */
@Entity
@Table(name = "ref_mouvement_stock_signe")
@Getter
@Setter
public class SigneMouvement extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_signe")
    private Long id;
}
