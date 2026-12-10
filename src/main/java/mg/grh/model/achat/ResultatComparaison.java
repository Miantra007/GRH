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

/** Résultat global d'un devis dans une analyse (table resultat_comparaison). */
@Entity @Table(name = "resultat_comparaison") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class ResultatComparaison {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_resultat") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_analyse", nullable = false) private AnalyseComparative analyse;
    @ManyToOne(optional = false) @JoinColumn(name = "id_devis", nullable = false) private DevisFournisseur devis;
    @Column(name = "montant_total", nullable = false) private BigDecimal montantTotal;
    @Column(name = "score_final", nullable = false) private BigDecimal scoreFinal;
    @Column(name = "nombre_seuils_depasse", nullable = false) private Integer nombreSeuilsDepasse = 0;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut_seuils", nullable = false) private StatutSeuils statutSeuils;
}
