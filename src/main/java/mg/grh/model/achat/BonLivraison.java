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

/** Bon de livraison (document du fournisseur) saisi à la réception (table bon_livraison). */
@Entity @Table(name = "bon_livraison") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class BonLivraison {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_bl") private Long id;
    @ManyToOne(optional = false) @JoinColumn(name = "id_bc", nullable = false) private BonCommande bonCommande;
    @Column(name = "numero_bl_fournisseur", nullable = false) private String numeroBlFournisseur;
    @Column(name = "date_livraison", nullable = false) private LocalDate dateLivraison;
    @Column(name = "nom_livreur") private String nomLivreur;
    @Column(name = "fichier_bl") private String fichierBl;
}
