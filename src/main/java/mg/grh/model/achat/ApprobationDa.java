package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Responsable;
import java.time.LocalDateTime;

@Entity @Table(name = "approbation_da")
@Getter @Setter @NoArgsConstructor
public class ApprobationDa {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_approbation_da") private Integer id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_da", nullable = false) private DemandeAchat demandeAchat;
    @ManyToOne(optional = false) @JoinColumn(name = "id_createur", nullable = false) private Responsable createur;
    @ManyToOne(optional = false) @JoinColumn(name = "niveau", nullable = false) private NiveauApprobation niveau;
    @ManyToOne(optional = false) @JoinColumn(name = "id_approbateur", nullable = false) private Responsable approbateur;
    @Column(name = "id_decision", nullable = false) private Integer decision;
    private String motif;
    @Column(name = "date_decision", nullable = false) private LocalDateTime dateDecision;
    public boolean estApprouvee() { return Integer.valueOf(1).equals(decision); }
}
