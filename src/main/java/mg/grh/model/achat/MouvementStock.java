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

/** Mouvement de stock : le stock est toujours calculé à partir de ces lignes (table mouvement_stock). */
@Entity @Table(name = "mouvement_stock") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class MouvementStock {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_mouvement") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_article", nullable = false) private Article article;
    @ManyToOne(optional = false) @JoinColumn(name = "id_type_mouvement", nullable = false) private TypeMouvement typeMouvement;
    @Column(nullable = false) private BigDecimal quantite;
    @ManyToOne(optional = false) @JoinColumn(name = "id_signe", nullable = false) private SigneMouvement signe;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut_stock", nullable = false) private StatutStock statutStock;
    @ManyToOne(optional = false) @JoinColumn(name = "id_responsable", nullable = false) private Responsable responsable;
    @Column(name = "date_mouvement", nullable = false) private LocalDateTime dateMouvement = LocalDateTime.now();
    @Column(name = "reference_type") private String referenceType;
    @Column(name = "reference_id") private Long referenceId;
    private String commentaire;

    public BigDecimal getQuantiteSignee() { return signe != null && signe.est("-1") ? quantite.negate() : quantite; }
}
