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

/** Fournisseur (compte responsable de rôle Fournisseur) invité à une consultation (table consultation_fournisseur). */
@Entity @Table(name = "consultation_fournisseur") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class ConsultationFournisseur {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_consultation_fournisseur") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_consultation", nullable = false) private Consultation consultation;
    /** responsable.id_responsable du compte fournisseur. */
    @ManyToOne(optional = false) @JoinColumn(name = "id_fournisseur", nullable = false) private Responsable fournisseur;
    @Column(name = "date_invitation") private LocalDateTime dateInvitation;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut", nullable = false) private StatutConsultationFournisseur statut;
    @OneToOne(mappedBy = "consultationFournisseur", fetch = FetchType.EAGER) private DevisFournisseur devis;

    public boolean estStatut(String code) { return statut != null && statut.est(code); }
}
