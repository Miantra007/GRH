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

/** Étape 12 : bon de retour fournisseur (table bon_retour). */
@Entity @Table(name = "bon_retour") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class BonRetour {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_retour") private Long id;
    @Column(nullable = false, unique = true) private String numero;
    @ManyToOne(optional = false) @JoinColumn(name = "id_bc", nullable = false) private BonCommande bonCommande;
    @ManyToOne(optional = false) @JoinColumn(name = "id_fournisseur", nullable = false) private Responsable fournisseur;
    @ManyToOne @JoinColumn(name = "id_reclamation") private Reclamation reclamation;
    @ManyToOne(optional = false) @JoinColumn(name = "id_createur", nullable = false) private Responsable createur;
    @Column(name = "date_retour", nullable = false) private LocalDate dateRetour = LocalDate.now();
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut", nullable = false) private StatutRetour statut;
    private String commentaire;

    @OneToMany(mappedBy = "bonRetour", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<BonRetourLigne> lignes = new ArrayList<>();

    public boolean estStatut(String code) { return statut != null && statut.est(code); }
}
