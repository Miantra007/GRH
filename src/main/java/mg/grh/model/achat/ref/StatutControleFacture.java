package mg.grh.model.achat.ref;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

/** Statut du contrôle d'une facture fournisseur (table ref_facture_fournisseur_statut_controle). */
@Entity
@Table(name = "ref_facture_fournisseur_statut_controle")
@Getter
@Setter
public class StatutControleFacture extends RefAchat {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_statut_controle")
    private Long id;
}
