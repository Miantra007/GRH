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

/** Étape 9 : surplus livré, en attente de la décision du Directeur Achat (table surplus_reception). */
@Entity @Table(name = "surplus_reception") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class SurplusReception {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_surplus") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_br_ligne", nullable = false) private BrLigne brLigne;
    @Column(name = "quantite_surplus", nullable = false) private BigDecimal quantiteSurplus;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut", nullable = false) private StatutSurplus statut;
    @ManyToOne(optional = false) @JoinColumn(name = "id_demandeur", nullable = false) private Responsable demandeur;
    @ManyToOne @JoinColumn(name = "id_decideur") private Responsable decideur;
    private String motif;
    @Column(name = "date_demande", nullable = false) private LocalDateTime dateDemande = LocalDateTime.now();
    @Column(name = "date_decision") private LocalDateTime dateDecision;

    public boolean estStatut(String code) { return statut != null && statut.est(code); }
}
