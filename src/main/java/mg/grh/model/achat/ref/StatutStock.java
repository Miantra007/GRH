package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Statut du stock : DISPONIBLE ou QUARANTAINE (table ref_mouvement_stock_statut_stock). */
@Entity
@Table(name = "ref_mouvement_stock_statut_stock")
@Getter
@Setter
public class StatutStock extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut_stock")
    private Long id;
}
