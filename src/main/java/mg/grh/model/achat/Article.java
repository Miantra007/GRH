package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "article")
@Getter @Setter @NoArgsConstructor
public class Article {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_article") private Integer id;
    private String code;
    private String designation;
    @ManyToOne @JoinColumn(name = "id_type_demande", nullable = false)
    private TypeDemande typeDemande;
    @ManyToOne @JoinColumn(name = "id_unite", nullable = false)
    private UniteMesure unite;
    @Column(nullable = false) private Boolean actif = true;
}
