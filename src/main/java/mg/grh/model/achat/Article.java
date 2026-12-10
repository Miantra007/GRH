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

/** Article achetable / stockable (table article). */
@Entity @Table(name = "article") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class Article {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_article") private Long id;
    @Column(nullable = false, unique = true) private String code;
    @Column(nullable = false) private String designation;
    private String description;
    @Column(nullable = false) private String unite = "piece";
    @Column(nullable = false) private Boolean actif = true;
    @Column(name = "date_creation", nullable = false) private LocalDateTime dateCreation = LocalDateTime.now();
}
