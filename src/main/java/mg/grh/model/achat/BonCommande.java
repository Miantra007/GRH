package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import mg.grh.model.Responsable;
import java.time.LocalDate; import java.time.LocalDateTime; import java.util.ArrayList; import java.util.List;
@Entity @Table(name="bon_commande") @Getter @Setter @NoArgsConstructor
public class BonCommande {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_bc") private Integer id;
 @Column(nullable=false,unique=true) private String numero;
 @OneToOne(optional=false) @JoinColumn(name="id_da",nullable=false,unique=true) private DemandeAchat demandeAchat;
 @ManyToOne(optional=false) @JoinColumn(name="id_fournisseur",nullable=false) private Fournisseur fournisseur;
 @ManyToOne(optional=false) @JoinColumn(name="id_proforma",nullable=false) private Proforma proforma;
 @ManyToOne(optional=false) @JoinColumn(name="id_acheteur",nullable=false) private Responsable acheteur;
 @Column(name="date_bc",nullable=false) private LocalDate dateBc;
 @Column(name="delai_livraison_jours") private Integer delaiLivraisonJours;
 @Column(name="delai_paiement_jours") private Integer delaiPaiementJours;
 private String conditions;
 @ManyToOne(optional=false) @JoinColumn(name="id_statut_bc",nullable=false) private StatutBc statutBc;
 @Column(name="version_courante",nullable=false) private Integer versionCourante=0;
 @Column(name="date_envoi") private LocalDateTime dateEnvoi;
 @OneToMany(mappedBy="bonCommande",cascade=CascadeType.ALL,orphanRemoval=true) @OrderBy("id ASC") private List<BcLigne> lignes=new ArrayList<>();
 @OneToMany(mappedBy="bonCommande",cascade=CascadeType.ALL,orphanRemoval=true) @OrderBy("noVersion DESC") private List<BcVersion> versions=new ArrayList<>();
}
