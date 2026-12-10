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

/** Critère du score multicritère et sa pondération (table critere_comparaison). */
@Entity @Table(name = "critere_comparaison") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class CritereComparaison {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_critere") private Long id;
    @Column(nullable = false, unique = true) private String code;
    @Column(nullable = false) private String libelle;
    @Column(nullable = false) private BigDecimal poids;
    @Column(nullable = false) private Boolean actif = true;
}
