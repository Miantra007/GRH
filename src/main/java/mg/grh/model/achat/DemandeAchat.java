package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Departement;
import mg.grh.model.Responsable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "demande_achat")
@Getter @Setter @NoArgsConstructor
public class DemandeAchat {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_da") private Integer id;
    @Column(nullable = false, unique = true) private String numero;
    @ManyToOne @JoinColumn(name = "id_type_demande", nullable = false) private TypeDemande typeDemande;
    @ManyToOne @JoinColumn(name = "id_dept", nullable = false) private Departement departement;
    @ManyToOne @JoinColumn(name = "id_centre_cout", nullable = false) private CentreCout centreCout;
    @ManyToOne @JoinColumn(name = "id_createur", nullable = false) private Responsable createur;
    @Column(nullable = false) private String justification;
    @Column(name = "date_souhaitee") private LocalDate dateSouhaitee;
    @ManyToOne @JoinColumn(name = "id_statut_da", nullable = false) private StatutDa statutDa;
    @Column(name = "date_creation", nullable = false) private LocalDateTime dateCreation;
    @Column(name = "date_soumission") private LocalDateTime dateSoumission;
    @ManyToOne @JoinColumn(name = "id_priorite_choix", nullable = false) private PrioriteChoix prioriteChoix;
    // Colonnes héritées : la validation fait foi dans directeur / dateValidationDirecteur.
    @ManyToOne @JoinColumn(name = "id_valideur_hierarchique") private Responsable valideurHierarchique;
    @Column(name = "date_validation_hierarchique") private LocalDateTime dateValidationHierarchique;
    /** Directeur du département demandeur qui a validé la DA (module 1, toutes DA : MP et HMP). */
    @ManyToOne @JoinColumn(name = "id_directeur") private Responsable directeur;
    @Column(name = "date_validation_directeur") private LocalDateTime dateValidationDirecteur;
    @ManyToOne @JoinColumn(name = "id_proforma_propose") private Proforma proformaPropose;
    @ManyToOne @JoinColumn(name = "id_proforma_retenu") private Proforma proformaRetenu;
    @ManyToOne @JoinColumn(name = "id_decideur_choix") private Responsable decideurChoix;
    @Column(name = "date_choix") private LocalDateTime dateChoix;
    @Column(name = "motif_choix") private String motifChoix;
    @OneToMany(mappedBy = "demandeAchat", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC") private List<DaLigne> lignes = new ArrayList<>();
    public boolean estHmp() { return typeDemande != null && "HMP".equals(typeDemande.getLibelle()); }
    public boolean estBrouillon() { return statutDa != null && "BROUILLON".equals(statutDa.getLibelle()); }
    /** Vrai dès que le directeur du département a validé la demande. */
    public boolean estValideeParDirecteur() { return directeur != null && dateValidationDirecteur != null; }
}
