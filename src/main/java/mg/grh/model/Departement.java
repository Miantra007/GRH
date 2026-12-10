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

    /** Directeur du département : c'est lui qui valide les demandes d'achat (Guide.md). */
    @ManyToOne
    @JoinColumn(name = "id_directeur")
    private Responsable directeur;

    /** Vrai pour le département qui porte la fonction achat : son directeur reçoit toutes les DA. */
    @Column(name = "est_service_achat", nullable = false)
    private Boolean estServiceAchat = false;

    public boolean estServiceAchat() { return Boolean.TRUE.equals(estServiceAchat); }

    /** Vrai si ce responsable est le directeur du département. */
    public boolean estDirige(Integer responsableId) {
        return directeur != null && responsableId != null && directeur.getId().equals(responsableId);
    }
}
