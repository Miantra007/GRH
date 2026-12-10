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

/** Ligne d'un bon de retour (table bon_retour_ligne). */
@Entity @Table(name = "bon_retour_ligne") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class BonRetourLigne {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_retour_ligne") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_retour", nullable = false) private BonRetour bonRetour;
    @ManyToOne @JoinColumn(name = "id_br_ligne") private BrLigne brLigne;
    @ManyToOne(optional = false) @JoinColumn(name = "id_article", nullable = false) private Article article;
    @Column(nullable = false) private BigDecimal quantite;
    @ManyToOne(optional = false) @JoinColumn(name = "id_motif", nullable = false) private MotifRetour motif;
    private String commentaire;
}
