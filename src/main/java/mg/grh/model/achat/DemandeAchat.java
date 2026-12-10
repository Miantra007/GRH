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

/** Étapes 1-2 : demande d'achat (DA) d'un département (table demande_achat). */
@Entity @Table(name = "demande_achat") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class DemandeAchat {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_da") private Long id;
    @Column(nullable = false, unique = true) private String numero;
    @ManyToOne(optional = false) @JoinColumn(name = "id_dept", nullable = false) private Departement departement;
    @ManyToOne(optional = false) @JoinColumn(name = "id_createur", nullable = false) private Responsable createur;
    @ManyToOne @JoinColumn(name = "id_centre_cout") private CentreCout centreCout;
    @Column(nullable = false) private String justification;
    @Column(name = "date_souhaitee") private LocalDate dateSouhaitee;
    @ManyToOne(optional = false) @JoinColumn(name = "id_priorite", nullable = false) private PrioriteDa priorite;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut", nullable = false) private StatutDa statut;
    @Column(name = "date_creation", nullable = false) private LocalDateTime dateCreation = LocalDateTime.now();
    @Column(name = "date_soumission") private LocalDateTime dateSoumission;
    @Column(name = "date_modification") private LocalDateTime dateModification;

    @OneToMany(mappedBy = "demande", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<DaLigne> lignes = new ArrayList<>();

    public boolean estStatut(String code) { return statut != null && statut.est(code); }
    /** Le demandeur peut modifier la DA tant qu'elle est en brouillon ou renvoyée pour correction. */
    public boolean estModifiable() { return estStatut("BROUILLON") || estStatut("A_CORRIGER"); }
    public BigDecimal getQuantiteTotaleAAcheter() {
        return lignes.stream().map(DaLigne::getQuantiteAAcheter).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
