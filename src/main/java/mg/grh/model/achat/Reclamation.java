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

/** Étape 11 : réclamation après réception, liée à la ligne de BC ET à la ligne reçue (table reclamation). */
@Entity @Table(name = "reclamation") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class Reclamation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_reclamation") private Long id;
    @Column(nullable = false, unique = true) private String numero;
    @ManyToOne(optional = false) @JoinColumn(name = "id_bc_ligne", nullable = false) private BcLigne bcLigne;
    @ManyToOne(optional = false) @JoinColumn(name = "id_br_ligne", nullable = false) private BrLigne brLigne;
    @ManyToOne(optional = false) @JoinColumn(name = "id_type_reclamation", nullable = false) private TypeReclamation type;
    @Column(nullable = false) private BigDecimal quantite;
    @Column(nullable = false) private String description;
    @Column(name = "date_constatation", nullable = false) private LocalDate dateConstatation = LocalDate.now();
    @ManyToOne(optional = false) @JoinColumn(name = "id_solution_demandee", nullable = false) private SolutionDemandee solutionDemandee;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut", nullable = false) private StatutReclamation statut;
    @ManyToOne(optional = false) @JoinColumn(name = "id_createur", nullable = false) private Responsable createur;
    @ManyToOne(optional = false) @JoinColumn(name = "id_fournisseur", nullable = false) private Responsable fournisseur;
    @Column(name = "date_creation", nullable = false) private LocalDateTime dateCreation = LocalDateTime.now();
    @Column(name = "date_envoi") private LocalDateTime dateEnvoi;

    @OneToMany(mappedBy = "reclamation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<ReclamationPiece> pieces = new ArrayList<>();

    @OneToMany(mappedBy = "reclamation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<ReponseReclamation> reponses = new ArrayList<>();

    public boolean estStatut(String code) { return statut != null && statut.est(code); }
    public ReponseReclamation getDerniereReponse() { return reponses.isEmpty() ? null : reponses.get(reponses.size() - 1); }
    public Article getArticle() { return bcLigne.getArticle(); }
}
