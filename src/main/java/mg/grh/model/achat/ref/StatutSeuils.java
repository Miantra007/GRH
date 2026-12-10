package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Résultat global des seuils d'un devis (table ref_resultat_comparaison_statut_seuils). */
@Entity
@Table(name = "ref_resultat_comparaison_statut_seuils")
@Getter
@Setter
public class StatutSeuils extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut_seuils")
    private Long id;
}
