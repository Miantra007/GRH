package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter; import lombok.NoArgsConstructor; import lombok.Setter;
import mg.grh.model.Responsable;
import java.time.LocalDateTime; import java.util.ArrayList; import java.util.List;
@Entity @Table(name="bc_version") @Getter @Setter @NoArgsConstructor
public class BcVersion {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) @Column(name="id_bc_version") private Integer id;
 @ManyToOne(optional=false) @JoinColumn(name="id_bc",nullable=false) private BonCommande bonCommande;
 @Column(name="no_version",nullable=false) private Integer noVersion;
 @Column(name="motif_avenant") private String motifAvenant;
 @ManyToOne(optional=false) @JoinColumn(name="id_createur",nullable=false) private Responsable createur;
 @Column(name="date_creation",nullable=false) private LocalDateTime dateCreation;
 @ManyToOne(optional=false) @JoinColumn(name="id_statut_bc_version",nullable=false) private StatutBcVersion statut;
 @OneToMany(mappedBy="version",cascade=CascadeType.ALL,orphanRemoval=true) private List<BcLigneVersion> lignes=new ArrayList<>();
}
