package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Responsable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity @Table(name = "confirmation_budget")
@Getter @Setter @NoArgsConstructor
public class ConfirmationBudget {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_confirmation") private Integer id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_da", nullable = false) private DemandeAchat demandeAchat;
    @Column(nullable = false) private BigDecimal montant;
    @Column(nullable = false) private Boolean disponible;
    @ManyToOne(optional = false) @JoinColumn(name = "id_responsable", nullable = false) private Responsable responsable;
    private String commentaire;
    @Column(name = "date_confirmation", nullable = false) private LocalDateTime dateConfirmation;
}
