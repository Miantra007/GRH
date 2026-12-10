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

/** Photo, vidéo ou rapport de test joint à une réclamation (table reclamation_piece). */
@Entity @Table(name = "reclamation_piece") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class ReclamationPiece {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_piece") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_reclamation", nullable = false) private Reclamation reclamation;
    @Column(name = "chemin_fichier", nullable = false) private String cheminFichier;
    @Column(name = "nom_fichier") private String nomFichier;
    @Column(name = "type_mime") private String typeMime;
    @Column(name = "date_ajout", nullable = false) private LocalDateTime dateAjout = LocalDateTime.now();
}
