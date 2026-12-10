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

/** Étape 8 : bon de réception interne ; plusieurs BR possibles par BC (table bon_reception). */
@Entity @Table(name = "bon_reception") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class BonReception {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_br") private Long id;
    @Column(nullable = false, unique = true) private String numero;
    @ManyToOne(optional = false) @JoinColumn(name = "id_bc", nullable = false) private BonCommande bonCommande;
    @ManyToOne @JoinColumn(name = "id_bl") private BonLivraison bonLivraison;
    @ManyToOne(optional = false) @JoinColumn(name = "id_magasinier", nullable = false) private Responsable magasinier;
    @Column(name = "date_reception", nullable = false) private LocalDateTime dateReception = LocalDateTime.now();
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut", nullable = false) private StatutBr statut;
    @Column(name = "date_validation") private LocalDateTime dateValidation;

    @OneToMany(mappedBy = "bonReception", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<BrLigne> lignes = new ArrayList<>();

    public boolean estStatut(String code) { return statut != null && statut.est(code); }
}
