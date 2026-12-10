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

/** Étape 5 : analyse comparative figée d'une consultation (table analyse_comparative). */
@Entity @Table(name = "analyse_comparative") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class AnalyseComparative {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_analyse") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_consultation", nullable = false) private Consultation consultation;
    @ManyToOne(optional = false) @JoinColumn(name = "id_createur", nullable = false) private Responsable createur;
    @Column(name = "date_analyse", nullable = false) private LocalDateTime dateAnalyse = LocalDateTime.now();
    private String commentaire;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut", nullable = false) private StatutAnalyse statut;

    @OneToMany(mappedBy = "analyse", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<AnalyseComparativeCritere> criteres = new ArrayList<>();

    @OneToMany(mappedBy = "analyse", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("scoreFinal DESC")
    private List<ResultatComparaison> resultats = new ArrayList<>();

    @OneToMany(mappedBy = "analyse", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<EvaluationDevis> evaluations = new ArrayList<>();

    public EvaluationDevis evaluation(Long devisId, String critere) {
        return evaluations.stream().filter(e -> e.getDevis().getId().equals(devisId) && e.getCodeCritere().equals(critere))
                .findFirst().orElse(null);
    }
    public AnalyseComparativeCritere critere(String code) {
        return criteres.stream().filter(c -> c.getCodeCritere().equals(code)).findFirst().orElse(null);
    }
    /** Le meilleur score = recommandation (pas une décision automatique). */
    public ResultatComparaison getRecommande() { return resultats.isEmpty() ? null : resultats.get(0); }
}
