package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Responsable;
import java.time.LocalDate;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
@Entity @Table(name="proforma") @Getter @Setter @NoArgsConstructor
public class Proforma {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_proforma") private Integer id;
 @ManyToOne @JoinColumn(name="id_da", nullable=false) private DemandeAchat demandeAchat;
 @ManyToOne @JoinColumn(name="id_fournisseur", nullable=false) private Fournisseur fournisseur;
 @Column(name="numero_proforma") private String numeroProforma;
 @Column(name="date_proforma", nullable=false) private LocalDate dateProforma;
 @Column(name="delai_livraison_jours", nullable=false) private Integer delaiLivraisonJours;
 @Column(name="delai_paiement_jours", nullable=false) private Integer delaiPaiementJours;
 // Origine du pro-forma : saisi par l'acheteur, OU déposé par le fournisseur lui-même.
 @ManyToOne @JoinColumn(name="id_acheteur") private Responsable acheteur;
 @ManyToOne @JoinColumn(name="id_fournisseur_saisie") private Responsable fournisseurSaisie;
 @OneToMany(mappedBy="proforma", cascade=CascadeType.ALL, orphanRemoval=true) private List<ProformaLigne> lignes = new ArrayList<>();
 /** Vrai si le fournisseur a déposé l'offre depuis son espace. */
 public boolean deposeParFournisseur() { return fournisseurSaisie != null; }
 public BigDecimal getTotal() { return lignes.stream().map(l -> l.getQuantite().multiply(l.getPrixUnitaire())).reduce(BigDecimal.ZERO, BigDecimal::add); }
}
