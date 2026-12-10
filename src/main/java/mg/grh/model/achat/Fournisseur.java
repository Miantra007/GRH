package mg.grh.model.achat;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
@Entity @Table(name = "fournisseur") @Getter @Setter @NoArgsConstructor
public class Fournisseur {
 @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name="id_fournisseur") private Integer id;
 private String nom; private String email; private String telephone; private String adresse; private String nif;
 @Column(nullable=false) private Boolean actif = true;
 /** Compte de connexion du fournisseur (rôle « Fournisseur »), s'il en a un. */
 @ManyToOne @JoinColumn(name="id_responsable") private mg.grh.model.Responsable compte;
}
