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

/** Ligne de réception : reçue = acceptée + refusée + quarantaine (table br_ligne). */
@Entity @Table(name = "br_ligne") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class BrLigne {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_br_ligne") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_br", nullable = false) private BonReception bonReception;
    @ManyToOne(optional = false) @JoinColumn(name = "id_bc_ligne", nullable = false) private BcLigne bcLigne;
    @Column(name = "quantite_recue", nullable = false) private BigDecimal quantiteRecue = BigDecimal.ZERO;
    @Column(name = "quantite_acceptee", nullable = false) private BigDecimal quantiteAcceptee = BigDecimal.ZERO;
    @Column(name = "quantite_refusee", nullable = false) private BigDecimal quantiteRefusee = BigDecimal.ZERO;
    @Column(name = "quantite_quarantaine", nullable = false) private BigDecimal quantiteQuarantaine = BigDecimal.ZERO;
    private String commentaire;

    public Article getArticle() { return bcLigne.getArticle(); }
}
