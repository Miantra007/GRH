package mg.grh.model.achat;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import mg.grh.model.Departement;
import mg.grh.model.Responsable;
import mg.grh.model.achat.ref.*;
import org.hibernate.annotations.DynamicInsert;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** Réponse du fournisseur à un BC : confirmée, refusée, modification demandée (table confirmation_commande). */
@Entity @Table(name = "confirmation_commande") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class ConfirmationCommande {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_confirmation") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_bc", nullable = false) private BonCommande bonCommande;
    @ManyToOne @JoinColumn(name = "id_responsable") private Responsable responsable;
    @ManyToOne(optional = false) @JoinColumn(name = "id_decision", nullable = false) private DecisionConfirmationBc decision;
    private String commentaire;
    @Column(name = "date_reponse", nullable = false) private LocalDateTime dateReponse = LocalDateTime.now();
}
