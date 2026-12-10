package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import mg.grh.model.Responsable;
import java.time.LocalDate; import java.util.ArrayList; import java.util.List;
/** Module 7 : facture fournisseur soumise au rapprochement à 3 pièces (BC + réception acceptée + facture). */
@Entity @Table(name="facture_fournisseur") @Getter @Setter @NoArgsConstructor
public class FactureFournisseur {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_facture") private Integer id;
 @Column(name="numero_interne",nullable=false,unique=true) private String numeroInterne;
 @Column(name="numero_facture",nullable=false) private String numeroFacture;
 @ManyToOne(optional=false) @JoinColumn(name="id_fournisseur",nullable=false) private Fournisseur fournisseur;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc",nullable=false) private BonCommande bonCommande;
 @Column(name="date_facture",nullable=false) private LocalDate dateFacture;
 @Column(name="date_echeance") private LocalDate dateEcheance;
 /** Null when the invoice was submitted directly by the supplier; set when entered by accounting. */
 @ManyToOne @JoinColumn(name="id_comptable") private Responsable comptable;
 @Column(name="document_path", length=500) private String documentPath;
 @ManyToOne(optional=false) @JoinColumn(name="id_statut_rapprochement",nullable=false) private StatutRapprochement statutRapprochement;
 @Column(name="motif_blocage") private String motifBlocage;
 @ManyToOne @JoinColumn(name="id_resp_exception") private Responsable respException;
 @Column(name="motif_exception") private String motifException;
 @ManyToOne(optional=false) @JoinColumn(name="id_statut_paiement",nullable=false) private StatutPaiement statutPaiement;
 @Column(nullable=false) private Boolean annulee=false;
 @OneToMany(mappedBy="facture",cascade=CascadeType.ALL,orphanRemoval=true) @OrderBy("id ASC") private List<FactureLigne> lignes=new ArrayList<>();
 private boolean statut(String libelle){return statutRapprochement!=null&&libelle.equals(statutRapprochement.getLibelle());}
 public boolean aRapprocher(){return statut("A_RAPPROCHER");}
 public boolean estConforme(){return statut("CONFORME");}
 public boolean estBloquee(){return statut("BLOQUEE");}
 public boolean estException(){return statut("EXCEPTION");}
 /** 7.5 : une facture conforme ou passée en exception motivée peut être comptabilisée puis payée. */
 public boolean estPayable(){return !Boolean.TRUE.equals(annulee)&&(estConforme()||estException());}
}
