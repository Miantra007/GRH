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

/** Devis / pro forma reçu d'un fournisseur (table devis_fournisseur). */
@Entity @Table(name = "devis_fournisseur") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class DevisFournisseur {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_devis") private Long id;
    @OneToOne(optional = false) @JoinColumn(name = "id_consultation_fournisseur", nullable = false, unique = true)
    private ConsultationFournisseur consultationFournisseur;
    @Column(name = "numero_devis") private String numeroDevis;
    @Column(name = "date_devis", nullable = false) private LocalDate dateDevis;
    @Column(name = "date_validite") private LocalDate dateValidite;
    @Column(name = "delai_livraison_jours") private Integer delaiLivraisonJours;
    @Column(name = "delai_paiement_jours") private Integer delaiPaiementJours;
    @Column(name = "frais_livraison", nullable = false) private BigDecimal fraisLivraison = BigDecimal.ZERO;
    private String conditions;
    @Column(name = "fichier_pdf") private String fichierPdf;
    @Column(name = "date_saisie", nullable = false) private LocalDateTime dateSaisie = LocalDateTime.now();

    @OneToMany(mappedBy = "devis", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<DevisLigne> lignes = new ArrayList<>();

    public Responsable getFournisseur() { return consultationFournisseur.getFournisseur(); }
    public BigDecimal getMontantHt() { return lignes.stream().map(DevisLigne::getMontantHt).reduce(BigDecimal.ZERO, BigDecimal::add); }
    public BigDecimal getMontantTva() { return lignes.stream().map(DevisLigne::getMontantTva).reduce(BigDecimal.ZERO, BigDecimal::add); }
    /** Montant de référence du comparatif : lignes TTC + frais obligatoires (transport...). */
    public BigDecimal getMontantTotal() {
        return getMontantHt().add(getMontantTva()).add(fraisLivraison == null ? BigDecimal.ZERO : fraisLivraison).setScale(2, RoundingMode.HALF_UP);
    }
}
