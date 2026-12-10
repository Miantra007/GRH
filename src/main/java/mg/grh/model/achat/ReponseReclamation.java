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

/** Réponse du fournisseur à une réclamation et suite donnée (table reponse_reclamation). */
@Entity @Table(name = "reponse_reclamation") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class ReponseReclamation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_reponse") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_reclamation", nullable = false) private Reclamation reclamation;
    @ManyToOne @JoinColumn(name = "id_responsable") private Responsable responsable;
    @Column(name = "reponse_fournisseur", nullable = false) private String reponseFournisseur;
    @ManyToOne @JoinColumn(name = "id_solution_proposee") private SolutionProposee solutionProposee;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut_decision", nullable = false) private StatutDecisionReponse statutDecision;
    @Column(name = "date_reponse", nullable = false) private LocalDateTime dateReponse = LocalDateTime.now();
}
