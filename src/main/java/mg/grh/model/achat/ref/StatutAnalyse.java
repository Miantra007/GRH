package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Statut d'une analyse comparative (table ref_analyse_comparative_statut). */
@Entity
@Table(name = "ref_analyse_comparative_statut")
@Getter
@Setter
public class StatutAnalyse extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut")
    private Long id;
}
