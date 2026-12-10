package mg.grh.service.achat;

import mg.grh.dto.achat.ControleStockForm;
import mg.grh.dto.achat.EtatArticle;
import mg.grh.dto.achat.LigneDistribution;
import mg.grh.dto.achat.LigneStock;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.model.achat.ref.*;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Étape 3 : vérification du stock et distribution interne.
 *  - le Directeur Achat contrôle le stock de chaque ligne d'une DA approuvée :
 *    quantite_a_acheter = quantite_demandee - quantite_servie_stock ;
 *  - le Magasinier confirme et enregistre la sortie vers le département (mouvement SORTIE_DEPARTEMENT).
 * Le stock disponible provient toujours des mouvements, jamais d'une valeur saisie dans la DA.
 */
@Service
public class StockAchatService {

    private final DemandeAchatRepository demandes;
    private final DaLigneRepository daLignes;
    private final ArticleRepository articles;
    private final MouvementStockRepository mouvements;
    private final ResponsableRepository responsables;
    private final QuantitesAchatService quantites;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;

    public StockAchatService(DemandeAchatRepository demandes, DaLigneRepository daLignes, ArticleRepository articles,
            MouvementStockRepository mouvements, ResponsableRepository responsables, QuantitesAchatService quantites,
            ReferenceAchatService refs, JournalAchatService journal) {
        this.demandes = demandes; this.daLignes = daLignes; this.articles = articles; this.mouvements = mouvements;
        this.responsables = responsables; this.quantites = quantites; this.refs = refs; this.journal = journal;
    }

    // ------------------------------------------------------------------ état du stock

    @Transactional(readOnly = true)
    public List<EtatArticle> etat() {
        return articles.findAllByOrderByDesignationAsc().stream().map(a -> {
            BigDecimal dispo = quantites.stockDisponible(a.getId());
            BigDecimal reserve = quantites.stockReserve(a.getId(), null);
            return new EtatArticle(a, dispo, quantites.stockQuarantaine(a.getId()), reserve, dispo.subtract(reserve).max(BigDecimal.ZERO));
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<MouvementStock> derniersMouvements() { return mouvements.findTop200ByOrderByDateMouvementDescIdDesc(); }

    @Transactional(readOnly = true)
    public List<Article> articles() { return articles.findByActifTrueOrderByDesignationAsc(); }

    /** Ajustement d'inventaire (magasinier) : entrée ou sortie de stock disponible, motif obligatoire. */
    @Transactional
    public void ajuster(Long articleId, int sens, BigDecimal quantite, String commentaire, Integer magasinierId) {
        Article a = articles.findById(articleId).orElseThrow(() -> new IllegalArgumentException("Article introuvable."));
        if (quantite == null || quantite.signum() <= 0) throw new IllegalArgumentException("La quantité doit être strictement positive.");
        if (commentaire == null || commentaire.isBlank()) throw new IllegalArgumentException("Le motif de l'ajustement est obligatoire.");
        if (sens < 0 && quantites.stockDisponible(articleId).compareTo(quantite) < 0)
            throw new IllegalStateException("Le stock disponible deviendrait négatif.");
        mouvement(a, "AJUSTEMENT", quantite, sens, "DISPONIBLE", magasinierId, "INVENTAIRE", null, commentaire.trim());
    }

    // ------------------------------------------------------------------ contrôle du stock (Directeur Achat)

    @Transactional(readOnly = true)
    public List<DemandeAchat> demandesAControler() { return demandes.findByStatutCodeOrderByDateSoumissionAsc("APPROUVEE"); }

    @Transactional(readOnly = true)
    public List<LigneStock> proposition(DemandeAchat da) {
        return da.getLignes().stream().map(l -> {
            Long art = l.getArticle().getId();
            BigDecimal dispo = quantites.stockDisponible(art);
            BigDecimal reserve = quantites.stockReserve(art, l.getId());
            BigDecimal libre = dispo.subtract(reserve).max(BigDecimal.ZERO);
            BigDecimal servie = da.estStatut("APPROUVEE") ? libre.min(l.getQuantiteDemandee()) : l.getQuantiteStock();
            BigDecimal aAcheter = da.estStatut("APPROUVEE") ? l.getQuantiteDemandee().subtract(servie) : l.getQuantiteAAcheter();
            return new LigneStock(l, dispo, reserve, libre, servie, aAcheter);
        }).toList();
    }

    @Transactional
    public void enregistrerControle(Long daId, ControleStockForm form, Integer directeurAchatId) {
        DemandeAchat da = demandes.findById(daId).orElseThrow(() -> new ResourceNotFoundException("Demande d'achat introuvable."));
        if (!da.estStatut("APPROUVEE")) throw new IllegalStateException("Le stock se contrôle sur une DA approuvée par le directeur du département.");
        Map<Long, BigDecimal> servies = new HashMap<>();
        if (form != null) form.getLignes().forEach(l -> { if (l.getDaLigneId() != null) servies.put(l.getDaLigneId(), l.getQuantiteServie()); });
        StringBuilder resume = new StringBuilder();
        BigDecimal totalServi = BigDecimal.ZERO;
        for (DaLigne l : da.getLignes()) {
            BigDecimal servie = servies.getOrDefault(l.getId(), BigDecimal.ZERO);
            if (servie == null) servie = BigDecimal.ZERO;
            if (servie.signum() < 0) throw new IllegalArgumentException("La quantité servie par le stock ne peut pas être négative.");
            if (servie.compareTo(l.getQuantiteDemandee()) > 0)
                throw new IllegalArgumentException(l.getArticle().getDesignation() + " : on ne peut pas servir plus que la quantité demandée.");
            BigDecimal libre = quantites.stockLibre(l.getArticle().getId(), l.getId());
            if (servie.compareTo(libre) > 0)
                throw new IllegalArgumentException(l.getArticle().getDesignation() + " : stock libre insuffisant (" + libre.stripTrailingZeros().toPlainString() + ").");
            l.setQuantiteStock(servie);
            l.setQuantiteAAcheter(l.getQuantiteDemandee().subtract(servie));
            totalServi = totalServi.add(servie);
            resume.append(l.getArticle().getDesignation()).append(" : demandé ").append(fmt(l.getQuantiteDemandee()))
                  .append(", servi stock ").append(fmt(servie)).append(", à acheter ").append(fmt(l.getQuantiteAAcheter())).append(". ");
        }
        da.setStatut(refs.ref(StatutDa.class, "EN_TRAITEMENT_ACHAT"));
        da.setDateModification(LocalDateTime.now());
        demandes.save(da);
        journal.historiser(DemandeAchatService.ENTITE, daId, "CONTROLE_STOCK", directeurAchatId, resume.toString().trim());
        if (totalServi.signum() > 0)
            journal.notifierRole("Magasinier", "Sortie de stock à effectuer : " + da.getNumero(),
                    "Remettre au département " + da.getDepartement().getNomDept() + " les quantités servies par le stock.", "/achat/stock/distributions");
        journal.notifierResponsable(da.getCreateur().getId(), "DA " + da.getNumero() + " en traitement achat", resume.toString().trim(), "/achat/demandes/" + daId);
    }

    // ------------------------------------------------------------------ distribution (Magasinier)

    @Transactional(readOnly = true)
    public List<LigneDistribution> distributions() {
        List<LigneDistribution> r = new ArrayList<>();
        for (DaLigne l : daLignes.lignesEnTraitement()) {
            BigDecimal aServir = quantites.aServir(l);
            if (aServir.signum() <= 0) continue;
            r.add(new LigneDistribution(l, quantites.distribue(l.getId()), aServir,
                    quantites.stockDisponible(l.getArticle().getId()), quantites.distribuable(l)));
        }
        return r;
    }

    @Transactional
    public void distribuer(Long daLigneId, BigDecimal quantite, Integer magasinierId) {
        DaLigne l = daLignes.findById(daLigneId).orElseThrow(() -> new ResourceNotFoundException("Ligne de DA introuvable."));
        DemandeAchat da = l.getDemande();
        if (!da.estStatut("EN_TRAITEMENT_ACHAT")) throw new IllegalStateException("La DA n'est pas en traitement achat.");
        if (quantite == null || quantite.signum() <= 0) throw new IllegalArgumentException("La quantité doit être strictement positive.");
        BigDecimal max = quantites.distribuable(l);
        if (quantite.compareTo(max) > 0)
            throw new IllegalArgumentException("Quantité distribuable maximale : " + fmt(max) + " (stock disponible et quantité à servir).");
        mouvement(l.getArticle(), "SORTIE_DEPARTEMENT", quantite, -1, "DISPONIBLE", magasinierId,
                QuantitesAchatService.REF_DA_LIGNE, l.getId(), "Distribution au département " + da.getDepartement().getNomDept() + " (" + da.getNumero() + ")");
        journal.historiser(DemandeAchatService.ENTITE, da.getId(), "DISTRIBUTION", magasinierId,
                fmt(quantite) + " " + l.getArticle().getUnite() + " de " + l.getArticle().getDesignation() + " remis au département");
        mouvements.flush();
        cloturerSiServie(da, magasinierId);
    }

    /** La DA est clôturée quand toutes ses lignes ont été entièrement remises au département (hors quantités annulées par avoir). */
    @Transactional
    public void cloturerSiServie(DemandeAchat da, Integer acteurId) {
        if (!da.estStatut("EN_TRAITEMENT_ACHAT")) return;
        boolean servie = da.getLignes().stream().allMatch(quantites::ligneServie);
        if (!servie) return;
        da.setStatut(refs.ref(StatutDa.class, "CLOTUREE"));
        da.setDateModification(LocalDateTime.now());
        demandes.save(da);
        journal.historiser(DemandeAchatService.ENTITE, da.getId(), "CLOTURE", acteurId, "Toutes les quantités ont été remises au département");
        journal.notifierResponsable(da.getCreateur().getId(), "DA " + da.getNumero() + " clôturée",
                "Toutes les quantités demandées vous ont été remises.", "/achat/demandes/" + da.getId());
    }

    /** Clôture manuelle par le Directeur Achat (ex. reliquat abandonné), motif obligatoire. */
    @Transactional
    public void cloturer(Long daId, String motif, Integer directeurAchatId) {
        DemandeAchat da = demandes.findById(daId).orElseThrow(() -> new ResourceNotFoundException("Demande d'achat introuvable."));
        if (!da.estStatut("EN_TRAITEMENT_ACHAT")) throw new IllegalStateException("Seule une DA en traitement achat peut être clôturée.");
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif de clôture est obligatoire.");
        da.setStatut(refs.ref(StatutDa.class, "CLOTUREE"));
        da.setDateModification(LocalDateTime.now());
        demandes.save(da);
        journal.historiser(DemandeAchatService.ENTITE, daId, "CLOTURE_MANUELLE", directeurAchatId, motif.trim());
    }

    // ------------------------------------------------------------------ mouvements

    /** Crée un mouvement de stock (quantité positive, sens porté par le signe). */
    @Transactional
    public MouvementStock mouvement(Article article, String type, BigDecimal quantite, int signe, String statutStock,
            Integer responsableId, String refType, Long refId, String commentaire) {
        MouvementStock m = new MouvementStock();
        m.setArticle(article);
        m.setTypeMouvement(refs.ref(TypeMouvement.class, type));
        m.setQuantite(quantite);
        m.setSigne(refs.ref(SigneMouvement.class, signe < 0 ? "-1" : "1"));
        m.setStatutStock(refs.ref(StatutStock.class, statutStock));
        m.setResponsable(responsable(responsableId));
        m.setReferenceType(refType);
        m.setReferenceId(refId);
        m.setCommentaire(commentaire);
        return mouvements.save(m);
    }

    /** Transfert d'un statut de stock vers un autre : un mouvement de sortie puis un mouvement d'entrée. */
    @Transactional
    public void transferer(Article article, String typeSortie, String typeEntree, BigDecimal quantite, String de, String vers,
            Integer responsableId, String refType, Long refId, String commentaire) {
        if (quantites.solde(article.getId(), de).compareTo(quantite) < 0)
            throw new IllegalStateException("Stock " + de.toLowerCase() + " insuffisant pour " + article.getDesignation() + ".");
        mouvement(article, typeSortie, quantite, -1, de, responsableId, refType, refId, commentaire);
        mouvement(article, typeEntree, quantite, 1, vers, responsableId, refType, refId, commentaire);
    }

    private Responsable responsable(Integer id) {
        return responsables.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }

    static String fmt(BigDecimal v) { return v == null ? "0" : v.stripTrailingZeros().toPlainString(); }
}
