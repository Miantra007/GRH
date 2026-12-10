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

/** Étape 2 : décision du directeur du département (table validation_da). */
@Entity @Table(name = "validation_da") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class ValidationDa {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_validation") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_da", nullable = false) private DemandeAchat demande;
    @ManyToOne(optional = false) @JoinColumn(name = "id_validateur", nullable = false) private Responsable validateur;
    @ManyToOne(optional = false) @JoinColumn(name = "id_decision", nullable = false) private DecisionValidationDa decision;
    private String commentaire;
    @Column(name = "date_decision", nullable = false) private LocalDateTime dateDecision = LocalDateTime.now();
}
