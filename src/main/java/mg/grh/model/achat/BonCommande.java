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

/** Étape 7 : bon de commande émis par l'entreprise (table bon_commande). */
@Entity @Table(name = "bon_commande") @DynamicInsert
@Getter @Setter @NoArgsConstructor
public class BonCommande {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) @Column(name = "id_bc") private Long id;
    @Column(nullable = false, unique = true) private String numero;
    @ManyToOne(optional = false) @JoinColumn(name = "id_da", nullable = false) private DemandeAchat demande;
    @ManyToOne(optional = false) @JoinColumn(name = "id_fournisseur", nullable = false) private Responsable fournisseur;
    @ManyToOne @JoinColumn(name = "id_devis") private DevisFournisseur devis;
    @ManyToOne(optional = false) @JoinColumn(name = "id_createur", nullable = false) private Responsable createur;
    @Column(name = "date_bc", nullable = false) private LocalDate dateBc = LocalDate.now();
    @Column(name = "delai_livraison_jours") private Integer delaiLivraisonJours;
    @Column(name = "delai_paiement_jours") private Integer delaiPaiementJours;
    private String conditions;
    @ManyToOne(optional = false) @JoinColumn(name = "id_statut", nullable = false) private StatutBc statut;
    @Column(name = "date_envoi") private LocalDateTime dateEnvoi;
    @Column(name = "date_confirmation") private LocalDateTime dateConfirmation;

    @OneToMany(mappedBy = "bonCommande", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT) @OrderBy("id ASC")
    private List<BcLigne> lignes = new ArrayList<>();

    public boolean estStatut(String code) { return statut != null && statut.est(code); }
    public BigDecimal getMontantHt() { return lignes.stream().map(BcLigne::getMontantHt).reduce(BigDecimal.ZERO, BigDecimal::add); }
    public BigDecimal getMontantTva() { return lignes.stream().map(BcLigne::getMontantTva).reduce(BigDecimal.ZERO, BigDecimal::add); }
    public BigDecimal getMontantTtc() { return getMontantHt().add(getMontantTva()); }
    /** Le BC peut être réceptionné une fois confirmé par le fournisseur. */
    public boolean estReceptionnable() { return estStatut("CONFIRME") || estStatut("PARTIELLEMENT_LIVRE"); }
}
