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

/** Étape 13 : facture officielle du fournisseur, enregistrée par le Financier (table facture_fournisseur). */
@Entity @Table(name = "facture_fournisseur") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class FactureFournisseur {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_facture") private Long id;
    @Column(name = "numero_interne", nullable = false, unique = true) private String numeroInterne;
    @Column(name = "numero_facture", nullable = false) private String numeroFacture;
    @ManyToOne(optional = false) @JoinColumn(name = "id_fournisseur", nullable = false) private Responsable fournisseur;
    @ManyToOne(optional = false) @JoinColumn(name = "id_bc", nullable = false) private BonCommande bonCommande;
    @Column(name = "date_facture", nullable = false) private LocalDate dateFacture;
    @Column(name = "date_echeance") private LocalDate dateEcheance;
    @Column(name = "fichier_pdf") private String fichierPdf;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut_controle", nullable = false) private StatutControleFacture statutControle;
    @Column(name = "motif_blocage") private String motifBlocage;
    @ManyToOne(optional = false) @JoinColumn(name = "id_comptable", nullable = false) private Responsable comptable;
    @Column(name = "date_saisie", nullable = false) private LocalDateTime dateSaisie = LocalDateTime.now();

    @OneToMany(mappedBy = "facture", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<FactureLigne> lignes = new ArrayList<>();

    public boolean estStatut(String code) { return statutControle != null && statutControle.est(code); }
    /** Seule une facture conforme, ou passée en exception motivée, peut être payée. */
    public boolean estPayable() { return estStatut("CONFORME") || estStatut("EXCEPTION"); }
    public BigDecimal getMontantHt() { return lignes.stream().map(FactureLigne::getMontantHt).reduce(BigDecimal.ZERO, BigDecimal::add); }
    public BigDecimal getMontantTva() { return lignes.stream().map(FactureLigne::getMontantTva).reduce(BigDecimal.ZERO, BigDecimal::add); }
    public BigDecimal getMontantTtc() { return getMontantHt().add(getMontantTva()); }
}
