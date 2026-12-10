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

/** Une ligne par devis et par critère : écart, seuil, alerte, note (table evaluation_devis). */
@Entity @Table(name = "evaluation_devis") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class EvaluationDevis {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_evaluation") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_analyse", nullable = false) private AnalyseComparative analyse;
    @ManyToOne(optional = false) @JoinColumn(name = "id_devis", nullable = false) private DevisFournisseur devis;
    @Column(name = "code_critere", nullable = false) private String codeCritere;
    @Column(name = "valeur_comparee", nullable = false) private BigDecimal valeurComparee;
    @Column(name = "ecart_defavorable", nullable = false) private BigDecimal ecartDefavorable = BigDecimal.ZERO;
    @Column(name = "ecart_pourcentage") private BigDecimal ecartPourcentage;
    @Column(name = "seuil_applique") private BigDecimal seuilApplique;
    @Column(name = "depasse_seuil", nullable = false) private Boolean depasseSeuil = false;
    @Column(nullable = false) private BigDecimal note;
    @Column(name = "poids_applique", nullable = false) private BigDecimal poidsApplique;
    @Column(name = "score_pondere", nullable = false) private BigDecimal scorePondere;
    private String commentaire;
}
