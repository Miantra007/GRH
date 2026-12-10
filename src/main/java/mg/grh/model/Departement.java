package mg.grh.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicInsert;

@Entity
@Table(name = "departement")
@DynamicInsert
@Getter
@Setter
@NoArgsConstructor
public class Departement implements Identifiable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id_dept")
    private Integer id;

    @Column(name = "nom_dept", length = 50)
    private String nomDept;

    /** Responsable du département : c'est lui qui émet les demandes d'achat. */
    @ManyToOne
    @JoinColumn(name = "id_responsable")
    private Responsable responsable;

    /** Directeur du département : c'est lui qui valide les demandes d'achat (étape 2 du processus achat). */
    @ManyToOne
    @JoinColumn(name = "id_directeur")
    private Responsable directeur;

    /** Nom du département qui porte la fonction achat : son directeur est le Directeur Achat. */
    public static final String NOM_SERVICE_ACHAT = "Achat";

    public boolean estServiceAchat() { return nomDept != null && nomDept.equalsIgnoreCase(NOM_SERVICE_ACHAT); }

    /** Vrai si ce responsable gère le département (il crée les demandes d'achat). */
    public boolean estGerePar(Integer responsableId) {
        return responsable != null && responsableId != null && responsable.getId().equals(responsableId);
    }

    /** Vrai si ce responsable est le directeur du département. */
    public boolean estDirige(Integer responsableId) {
        return directeur != null && responsableId != null && directeur.getId().equals(responsableId);
    }
}
