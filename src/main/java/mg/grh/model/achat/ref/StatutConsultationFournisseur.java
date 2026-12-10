package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Statut d'un fournisseur invité à une consultation (table ref_consultation_fournisseur_statut). */
@Entity
@Table(name = "ref_consultation_fournisseur_statut")
@Getter
@Setter
public class StatutConsultationFournisseur extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut")
    private Long id;
}
