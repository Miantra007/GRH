package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import mg.grh.model.Responsable;

@Entity
@Table(name = "da_ligne")
@Getter @Setter @NoArgsConstructor
public class DaLigne {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_da_ligne") private Integer id;
    @ManyToOne @JoinColumn(name = "id_da", nullable = false) private DemandeAchat demandeAchat;
    @ManyToOne @JoinColumn(name = "id_article", nullable = false) private Article article;
    @ManyToOne @JoinColumn(name = "id_type_demande", nullable = false) private TypeDemande typeDemande;
    @Column(nullable = false) private BigDecimal quantite;
    private String commentaire;
    @Column(name = "quantite_depuis_stock", nullable = false) private BigDecimal quantiteDepuisStock = BigDecimal.ZERO;
    @ManyToOne @JoinColumn(name = "id_magasinier_verif") private Responsable magasinierVerif;
    @Column(name = "date_verif_stock") private LocalDateTime dateVerifStock;
}
