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

/** Budget annuel alloué à un centre de coût (table budget). */
@Entity @Table(name = "budget") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class Budget {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_budget") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_centre_cout", nullable = false) private CentreCout centreCout;
    @Column(nullable = false) private Integer annee;
    @Column(name = "montant_alloue", nullable = false) private BigDecimal montantAlloue;
}
