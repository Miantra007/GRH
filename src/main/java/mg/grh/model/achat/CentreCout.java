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

/** Centre de coût d'un département (table centre_cout). */
@Entity @Table(name = "centre_cout") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class CentreCout {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_centre_cout") private Long id;
    private String code;
    @Column(nullable = false) private String libelle;
    @ManyToOne @JoinColumn(name = "id_dept") private Departement departement;
}
