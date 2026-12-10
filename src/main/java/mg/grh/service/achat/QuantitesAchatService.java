package mg.grh.service.achat;

import mg.grh.model.achat.BcLigne;
import mg.grh.model.achat.DaLigne;
import mg.grh.model.achat.Reclamation;
import mg.grh.model.achat.ReponseReclamation;
import mg.grh.repository.achat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Calculs de quantités du processus d'achat, toujours dérivés des pièces enregistrées :
 *  - stock = somme des mouvements (jamais une valeur saisie) ;
 *  - quantité conforme d'une ligne de BC = acceptée sur les BR validés + surplus acceptés
 *    - quantités en réclamation (défaut découvert après réception) ;
 *  - RLA = commandée - conforme - annulée officiellement (réclamation soldée par avoir/remboursement) ;
 *  - quantité à servir d'une ligne de DA = partie prévue sur stock + reçue conforme - déjà distribuée.
 */
@Service
@Transactional(readOnly = true)
public class QuantitesAchatService {

    public static final String REF_DA_LIGNE = "DA_LIGNE";
    private static final List<String> MOUVEMENTS_DISTRIBUTION = List.of("SORTIE_DEPARTEMENT", "ENTREE_RETOUR");

    private final MouvementStockRepository mouvements;
    private final BrLigneRepository brLignes;
    private final SurplusReceptionRepository surplus;
    private final ReclamationRepository reclamations;
    private final FactureLigneRepository factureLignes;
    private final BcLigneRepository bcLignes;
    private final DaLigneRepository daLignes;

    public QuantitesAchatService(MouvementStockRepository mouvements, BrLigneRepository brLignes, SurplusReceptionRepository surplus,
            ReclamationRepository reclamations, FactureLigneRepository factureLignes, BcLigneRepository bcLignes, DaLigneRepository daLignes) {
        this.mouvements = mouvements; this.brLignes = brLignes; this.surplus = surplus; this.reclamations = reclamations;
        this.factureLignes = factureLignes; this.bcLignes = bcLignes; this.daLignes = daLignes;
    }

    // ------------------------------------------------------------------ stock

    public BigDecimal stockDisponible(Long articleId) { return mouvements.solde(articleId, "DISPONIBLE"); }

    public BigDecimal stockQuarantaine(Long articleId) { return mouvements.solde(articleId, "QUARANTAINE"); }

    public BigDecimal solde(Long articleId, String statutStock) { return mouvements.solde(articleId, statutStock); }

    /** Stock réservé par les DA en traitement (quantités prévues sur stock ou reçues pour elles, pas encore distribuées). */
    public BigDecimal stockReserve(Long articleId, Long daLigneExclue) {
        return daLignes.lignesEnTraitementParArticle(articleId).stream()
                .filter(l -> daLigneExclue == null || !l.getId().equals(daLigneExclue))
                .map(this::aServir).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Stock disponible non réservé, utilisable pour servir une nouvelle DA. */
    public BigDecimal stockLibre(Long articleId, Long daLigneExclue) {
        return stockDisponible(articleId).subtract(stockReserve(articleId, daLigneExclue)).max(BigDecimal.ZERO);
    }

    // ------------------------------------------------------------------ ligne de DA

    /** Quantité déjà remise au département (sorties - retours du département). */
    public BigDecimal distribue(Long daLigneId) {
        return mouvements.sommeReference(REF_DA_LIGNE, daLigneId, MOUVEMENTS_DISTRIBUTION).negate().max(BigDecimal.ZERO);
    }

    /** Quantité reçue conforme via les bons de commande de cette ligne de DA. */
    public BigDecimal conformeRecu(Long daLigneId) {
        return bcLignes.actives(daLigneId).stream().map(this::conforme).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Quantité de la ligne de DA annulée officiellement (avoir / remboursement) : elle ne sera jamais remise. */
    public BigDecimal annuleeDaLigne(Long daLigneId) {
        return bcLignes.actives(daLigneId).stream().map(b -> annulee(b.getId())).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** La ligne est entièrement servie : remis au département >= demandé - annulé. */
    public boolean ligneServie(DaLigne l) {
        return distribue(l.getId()).compareTo(l.getQuantiteDemandee().subtract(annuleeDaLigne(l.getId()))) >= 0;
    }

    /** Ce que le magasinier doit encore remettre au département pour cette ligne. */
    public BigDecimal aServir(DaLigne l) {
        BigDecimal deja = distribue(l.getId());
        BigDecimal prevu = l.getQuantiteStock().add(conformeRecu(l.getId())).subtract(deja);
        return prevu.min(l.getQuantiteDemandee().subtract(deja)).max(BigDecimal.ZERO);
    }

    /** Ce qui peut être distribué maintenant : à servir, dans la limite du stock disponible. */
    public BigDecimal distribuable(DaLigne l) {
        return aServir(l).min(stockDisponible(l.getArticle().getId())).max(BigDecimal.ZERO);
    }

    // ------------------------------------------------------------------ ligne de BC

    public BigDecimal accepteeValidee(Long bcLigneId) { return brLignes.accepteeValidee(bcLigneId); }

    public BigDecimal recueValidee(Long bcLigneId) { return brLignes.recueValidee(bcLigneId); }

    public BigDecimal surplusAccepte(Long bcLigneId) { return surplus.somme(bcLigneId, "ACCEPTE"); }

    public BigDecimal surplusEnAttente(Long bcLigneId) { return surplus.somme(bcLigneId, "EN_ATTENTE"); }

    /** Quantités déclarées défectueuses après réception (réclamations non annulées). */
    public BigDecimal reclamee(Long bcLigneId) {
        return reclamations.findByBcLigneId(bcLigneId).stream().filter(r -> !r.estStatut("ANNULEE"))
                .map(Reclamation::getQuantite).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Quantité annulée officiellement : réclamation soldée par un avoir ou un remboursement (pas de remplacement attendu). */
    public BigDecimal annulee(Long bcLigneId) {
        return reclamations.findByBcLigneId(bcLigneId).stream()
                .filter(r -> r.estStatut("ACCEPTEE") || r.estStatut("RESOLUE"))
                .filter(r -> {
                    ReponseReclamation rep = r.getDerniereReponse();
                    return rep != null && rep.getSolutionProposee() != null
                            && (rep.getSolutionProposee().est("AVOIR") || rep.getSolutionProposee().est("REMBOURSEMENT"));
                })
                .map(Reclamation::getQuantite).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /** Quantité reçue conforme : acceptée (BR validés) + surplus accepté - défauts réclamés. */
    public BigDecimal conforme(BcLigne l) {
        return accepteeValidee(l.getId()).add(surplusAccepte(l.getId())).subtract(reclamee(l.getId())).max(BigDecimal.ZERO);
    }

    /** RLA = quantité commandée - quantité cumulée reçue conforme - quantité annulée officiellement. */
    public BigDecimal rla(BcLigne l) {
        return l.getQuantite().subtract(conforme(l)).subtract(annulee(l.getId())).max(BigDecimal.ZERO);
    }

    public BigDecimal dejaFacturee(Long bcLigneId, Long factureExclue) {
        return factureLignes.dejaFacturee(bcLigneId, factureExclue == null ? -1L : factureExclue);
    }
}
