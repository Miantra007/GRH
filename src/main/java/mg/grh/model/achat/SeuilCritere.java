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

/** Seuil de tolérance versionné par date de validité (table seuil_critere). */
@Entity @Table(name = "seuil_critere") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class SeuilCritere {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_seuil") private Long id;
    @Column(name = "code_critere", nullable = false) private String codeCritere;
    @Column(name = "valeur_seuil", nullable = false) private BigDecimal valeurSeuil;
    @ManyToOne(optional = false) @JoinColumn(name = "id_unite", nullable = false) private UniteSeuil unite;
    @Column(name = "date_debut_validite", nullable = false) private LocalDate dateDebutValidite = LocalDate.now();
    @Column(name = "date_fin_validite") private LocalDate dateFinValidite;
    @Column(nullable = false) private Boolean actif = true;
    private String commentaire;
}
