package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Departement;
import mg.grh.model.Responsable;
import mg.grh.model.achat.ref.*;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Ligne de DA : quantité demandée, servie par le stock et à acheter (table da_ligne). */
@Entity @Table(name = "da_ligne") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class DaLigne {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_da_ligne") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_da", nullable = false) private DemandeAchat demande;
    @ManyToOne(optional = false) @JoinColumn(name = "id_article", nullable = false) private Article article;
    @Column(name = "quantite_demandee", nullable = false) private BigDecimal quantiteDemandee;
    /** Quantité servie par le stock (décidée au contrôle du stock). */
    @Column(name = "quantite_stock", nullable = false) private BigDecimal quantiteStock = BigDecimal.ZERO;
    /** quantite_a_acheter = quantite_demandee - quantite_stock. */
    @Column(name = "quantite_a_acheter", nullable = false) private BigDecimal quantiteAAcheter = BigDecimal.ZERO;
    private String specification;
}
