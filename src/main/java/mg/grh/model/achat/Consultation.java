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

/** Étape 4 : consultation des fournisseurs pour une DA (table consultation). */
@Entity @Table(name = "consultation") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class Consultation {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_consultation") private Long id;
    @Column(nullable = false, unique = true) private String numero;
    @ManyToOne(optional = false) @JoinColumn(name = "id_da", nullable = false) private DemandeAchat demande;
    @ManyToOne(optional = false) @JoinColumn(name = "id_acheteur", nullable = false) private Responsable acheteur;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut", nullable = false) private StatutConsultation statut;
    @Column(name = "date_creation", nullable = false) private LocalDateTime dateCreation = LocalDateTime.now();
    @Column(name = "date_cloture") private LocalDateTime dateCloture;
    private String commentaire;

    @OneToMany(mappedBy = "consultation", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<ConsultationFournisseur> fournisseurs = new ArrayList<>();

    public boolean estStatut(String code) { return statut != null && statut.est(code); }
    public long getNombreDevis() { return fournisseurs.stream().filter(f -> f.getDevis() != null).count(); }
}
