package mg.grh.service.achat;

import mg.grh.dto.achat.LigneReception;
import mg.grh.dto.achat.ReceptionForm;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;

/**
 * Module 6 : bon de livraison (BL) et reste à livrer (RAL), avec le bon de réception
 * qui contrôle la qualité et la quantité de ce que le livreur apporte.
 *
 * Règles du processus :
 *  - 6.1 le livreur remet le BL au magasinier à l'arrivée ;
 *  - 6.2 le BL doit correspondre au bon de réception (qualité et quantité) ;
 *  - 6.3 livraison partielle : le RAL est calculé et la ligne de commande reste ouverte ;
 *  - 6.4 chaque nouvelle livraison crée un nouveau BR sur la même ligne de commande ;
 *  - 5.6 la validation du BR fait entrer en stock la seule quantité acceptée, une seule fois ;
 *  - 5.7 la ligne est close quand le cumul accepté atteint la quantité commandée.
 */
@Service
public class ReceptionLivraisonService {

    private final BonCommandeRepository bcRepo;
    private final BcLigneRepository bcLigneRepo;
    private final BcVersionRepository versionRepo;
    private final BonLivraisonRepository blRepo;
    private final BonReceptionRepository brRepo;
    private final BrLigneRepository brLigneRepo;
    private final StatutBrRepository statutBrRepo;
    private final StatutBcRepository statutBcRepo;
    private final MouvementStockRepository mouvementRepo;
    private final TypeMouvementRepository typeMouvementRepo;
    private final StatutStockRepository statutStockRepo;
    private final ResponsableRepository responsableRepo;

    public ReceptionLivraisonService(BonCommandeRepository bcRepo, BcLigneRepository bcLigneRepo, BcVersionRepository versionRepo,
            BonLivraisonRepository blRepo, BonReceptionRepository brRepo, BrLigneRepository brLigneRepo,
            StatutBrRepository statutBrRepo, StatutBcRepository statutBcRepo, MouvementStockRepository mouvementRepo,
            TypeMouvementRepository typeMouvementRepo, StatutStockRepository statutStockRepo, ResponsableRepository responsableRepo) {
        this.bcRepo = bcRepo; this.bcLigneRepo = bcLigneRepo; this.versionRepo = versionRepo; this.blRepo = blRepo;
        this.brRepo = brRepo; this.brLigneRepo = brLigneRepo; this.statutBrRepo = statutBrRepo; this.statutBcRepo = statutBcRepo;
        this.mouvementRepo = mouvementRepo; this.typeMouvementRepo = typeMouvementRepo; this.statutStockRepo = statutStockRepo;
        this.responsableRepo = responsableRepo;
    }

    /* ------------------------------------------------------------------ lectures */

    /** BC engagés auprès du fournisseur et pas encore entièrement reçus. */
    @Transactional(readOnly = true)
    public List<BonCommande> commandesALivrer() {
        return bcRepo.findAllByOrderByDateBcDesc().stream()
                .filter(bc -> List.of("ENVOYE", "PARTIEL").contains(bc.getStatutBc().getLibelle()))
                .toList();
    }

    @Transactional(readOnly = true)
    public BonCommande commande(Integer bcId) {
        return bcRepo.findById(bcId).orElseThrow(() -> new ResourceNotFoundException("Bon de commande introuvable."));
    }

    @Transactional(readOnly = true)
    public List<BonReception> receptions() { return brRepo.findAllByOrderByDateReceptionDescIdDesc(); }

    @Transactional(readOnly = true)
    public List<BonReception> receptions(Integer bcId) { return brRepo.findByBonCommandeIdOrderByIdAsc(bcId); }

    @Transactional(readOnly = true)
    public BonReception reception(Integer brId) {
        return brRepo.findById(brId).orElseThrow(() -> new ResourceNotFoundException("Bon de réception introuvable."));
    }

    @Transactional(readOnly = true)
    public List<BonLivraison> livraisons(Integer bcId) { return blRepo.findByBonCommandeIdOrderByDateLivraisonAscIdAsc(bcId); }

    /**
     * 6.3 : état livraison de chaque ligne du BC (commandé, reçu, accepté, RAL).
     * Les quantités commandées viennent de la version courante du BC (avenants compris).
     */
    @Transactional(readOnly = true)
    public List<LigneReception> etatLignes(Integer bcId) {
        BonCommande bc = commande(bcId);
        Map<Integer, BigDecimal> commandees = quantitesCommandees(bc);
        List<LigneReception> etat = new ArrayList<>();
        for (BcLigne ligne : bcLigneRepo.findByBonCommandeIdOrderByIdAsc(bcId)) {
            etat.add(new LigneReception(ligne,
                    commandees.getOrDefault(ligne.getId(), BigDecimal.ZERO),
                    brLigneRepo.cumulRecu(ligne.getId()),
                    brLigneRepo.cumulAccepte(ligne.getId())));
        }
        return etat;
    }

    /** RAL total du BC : somme des restes à livrer de ses lignes. */
    @Transactional(readOnly = true)
    public BigDecimal ralTotal(Integer bcId) {
        return etatLignes(bcId).stream().map(LigneReception::getRal).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    /* ------------------------------------------------------------------ écritures */

    /**
     * 6.1, 6.2, 6.4 : enregistre le BL remis par le livreur et le bon de réception correspondant.
     * Le BR est créé en BROUILLON : il n'alimente le stock qu'à sa validation.
     */
    @Transactional
    public BonReception enregistrer(Integer bcId, Integer magasinierId, ReceptionForm form) {
        BonCommande bc = commande(bcId);
        if (!List.of("ENVOYE", "PARTIEL").contains(bc.getStatutBc().getLibelle()))
            throw new IllegalStateException("Seul un BC envoyé au fournisseur et non soldé peut recevoir une livraison.");
        if (form == null || form.getNumeroBl() == null || form.getNumeroBl().isBlank())
            throw new IllegalArgumentException("Le numéro du bon de livraison du fournisseur est obligatoire.");
        String numeroBl = form.getNumeroBl().trim();
        if (numeroBl.length() > 50) throw new IllegalArgumentException("Le numéro du BL est limité à 50 caractères.");
        if (blRepo.existsByBonCommandeIdAndNumeroBlFournisseur(bcId, numeroBl))
            throw new IllegalStateException("Ce bon de livraison est déjà enregistré pour ce BC.");
        LocalDate dateLivraison = form.getDateLivraison() == null ? LocalDate.now() : form.getDateLivraison();
        if (dateLivraison.isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La date de livraison ne peut pas être dans le futur.");
        if (form.getNomLivreur() != null && form.getNomLivreur().length() > 100)
            throw new IllegalArgumentException("Le nom du livreur est limité à 100 caractères.");

        Responsable magasinier = responsable(magasinierId);
        Map<Integer, BigDecimal> commandees = quantitesCommandees(bc);
        Map<Integer, BcLigne> lignesBc = new LinkedHashMap<>();
        for (BcLigne l : bcLigneRepo.findByBonCommandeIdOrderByIdAsc(bcId)) lignesBc.put(l.getId(), l);

        BonLivraison bl = new BonLivraison();
        bl.setBonCommande(bc); bl.setNumeroBlFournisseur(numeroBl); bl.setDateLivraison(dateLivraison);
        bl.setNomLivreur(form.getNomLivreur() == null || form.getNomLivreur().isBlank() ? null : form.getNomLivreur().trim());
        bl = blRepo.save(bl);

        BonReception br = new BonReception();
        // numéro provisoire : la colonne numero est en VARCHAR(30), un UUID complet ne tiendrait pas
        br.setNumero("TMP-" + UUID.randomUUID().toString().substring(0, 20));
        br.setBonCommande(bc); br.setBonLivraison(bl); br.setMagasinier(magasinier);
        br.setDateReception(dateLivraison); br.setStatutBr(statutBr("BROUILLON"));
        br = brRepo.saveAndFlush(br);
        br.setNumero("BR-" + Year.now().getValue() + "-" + String.format("%05d", br.getId()));

        boolean auMoinsUneLigne = false;
        Set<Integer> vues = new HashSet<>();
        for (ReceptionForm.Ligne saisie : form.getLignes()) {
            if (saisie == null || saisie.getBcLigneId() == null) continue;
            BigDecimal recue = valeur(saisie.getQteRecue());
            BigDecimal acceptee = valeur(saisie.getQteAcceptee());
            BigDecimal refusee = valeur(saisie.getQteRefusee());
            BigDecimal quarantaine = valeur(saisie.getQteQuarantaine());
            if (recue.signum() == 0 && acceptee.signum() == 0 && refusee.signum() == 0 && quarantaine.signum() == 0) continue;

            BcLigne ligne = lignesBc.get(saisie.getBcLigneId());
            if (ligne == null) throw new IllegalArgumentException("Une ligne saisie n'appartient pas à ce bon de commande.");
            if (!vues.add(ligne.getId())) throw new IllegalArgumentException("La même ligne de commande est saisie deux fois.");
            if (recue.signum() < 0 || acceptee.signum() < 0 || refusee.signum() < 0 || quarantaine.signum() < 0)
                throw new IllegalArgumentException("Les quantités d'une réception ne peuvent pas être négatives.");
            // 5.2 : la contrainte de la base exige reçu = accepté + refusé + quarantaine
            if (recue.compareTo(acceptee.add(refusee).add(quarantaine)) != 0)
                throw new IllegalArgumentException("Ligne " + ligne.getArticle().getDesignation()
                        + " : la quantité reçue doit être égale à acceptée + refusée + quarantaine.");
            // 5.7 / 6.3 : le cumul accepté ne doit jamais dépasser la quantité commandée
            BigDecimal commandee = commandees.getOrDefault(ligne.getId(), BigDecimal.ZERO);
            BigDecimal dejaAccepte = brLigneRepo.cumulAccepte(ligne.getId());
            if (dejaAccepte.add(acceptee).compareTo(commandee) > 0)
                throw new IllegalStateException("Ligne " + ligne.getArticle().getDesignation()
                        + " : le cumul accepté (" + dejaAccepte.add(acceptee) + ") dépasse la quantité commandée (" + commandee
                        + "). Refusez le surplus ou placez-le en quarantaine, puis faites valider un surplus de réception par l'achat.");

            BrLigne brLigne = new BrLigne();
            brLigne.setBonReception(br); brLigne.setBonCommande(bc); brLigne.setBcLigne(ligne);
            brLigne.setQteRecue(recue); brLigne.setQteAcceptee(acceptee);
            brLigne.setQteRefusee(refusee); brLigne.setQteQuarantaine(quarantaine);
            brLigne.setCommentaire(saisie.getCommentaire() == null || saisie.getCommentaire().isBlank() ? null : saisie.getCommentaire().trim());
            br.getLignes().add(brLigne);
            auMoinsUneLigne = true;
        }
        if (!auMoinsUneLigne) throw new IllegalArgumentException("Saisissez au moins une ligne reçue.");
        return brRepo.save(br);
    }

    /**
     * 5.6 : valide la réception. Le stock augmente une seule fois, de la quantité acceptée ;
     * la quantité en quarantaine entre en « lot 40 », à part et non disponible.
     * 5.7 : la ligne de commande est close quand le cumul accepté atteint la quantité commandée.
     */
    @Transactional
    public void valider(Integer brId, Integer magasinierId) {
        BonReception br = reception(brId);
        if (!br.estBrouillon()) throw new IllegalStateException("Seule une réception en brouillon peut être validée.");
        if (!br.getMagasinier().getId().equals(magasinierId))
            throw new SecurityException("Seul le magasinier qui a saisi la réception peut la valider.");
        if (br.getLignes().isEmpty()) throw new IllegalStateException("La réception ne comporte aucune ligne.");

        BonCommande bc = br.getBonCommande();
        Map<Integer, BigDecimal> commandees = quantitesCommandees(bc);
        Responsable acteur = responsable(magasinierId);
        TypeMouvement entree = typeMouvement("ENTREE_RECEPTION");
        StatutStock disponible = statutStock("DISPONIBLE");
        StatutStock lot40 = statutStock("LOT_40");

        for (BrLigne ligne : br.getLignes()) {
            BigDecimal commandee = commandees.getOrDefault(ligne.getBcLigne().getId(), BigDecimal.ZERO);
            if (brLigneRepo.cumulAccepte(ligne.getBcLigne().getId()).add(ligne.getQteAcceptee()).compareTo(commandee) > 0)
                throw new IllegalStateException("Ligne " + ligne.getBcLigne().getArticle().getDesignation()
                        + " : une autre réception a été validée entre-temps, le cumul accepté dépasserait la commande.");
            if (ligne.getQteAcceptee().signum() > 0)
                mouvement(ligne, entree, disponible, ligne.getQteAcceptee(), acteur, "Réception " + br.getNumero() + " : quantité acceptée.");
            if (ligne.getQteQuarantaine().signum() > 0)
                mouvement(ligne, entree, lot40, ligne.getQteQuarantaine(), acteur, "Réception " + br.getNumero() + " : lot à part (lot 40).");
        }

        br.setStatutBr(statutBr("VALIDE"));
        br.setDateValidation(LocalDateTime.now());
        brRepo.save(br);

        // 5.7 : clôture des lignes soldées, puis statut du BC (PARTIEL tant qu'il reste du RAL)
        boolean toutRecu = true;
        for (BcLigne ligne : bcLigneRepo.findByBonCommandeIdOrderByIdAsc(bc.getId())) {
            BigDecimal commandee = commandees.getOrDefault(ligne.getId(), BigDecimal.ZERO);
            boolean soldee = brLigneRepo.cumulAccepte(ligne.getId()).compareTo(commandee) >= 0;
            if (soldee && !Boolean.TRUE.equals(ligne.getLigneClose())) { ligne.setLigneClose(true); bcLigneRepo.save(ligne); }
            if (!soldee) toutRecu = false;
        }
        bc.setStatutBc(statutBc(toutRecu ? "RECU" : "PARTIEL"));
        bcRepo.save(bc);
    }

    /** Annule une réception encore en brouillon : aucun mouvement de stock n'a été écrit. */
    @Transactional
    public void annuler(Integer brId, Integer magasinierId) {
        BonReception br = reception(brId);
        if (!br.estBrouillon()) throw new IllegalStateException("Seule une réception en brouillon peut être annulée.");
        if (!br.getMagasinier().getId().equals(magasinierId))
            throw new SecurityException("Seul le magasinier qui a saisi la réception peut l'annuler.");
        br.setStatutBr(statutBr("ANNULE"));
        brRepo.save(br);
    }

    /* ------------------------------------------------------------------ utilitaires */

    /** Quantités de la version courante (dernière version approuvée) du BC, par ligne. */
    private Map<Integer, BigDecimal> quantitesCommandees(BonCommande bc) {
        Map<Integer, BigDecimal> quantites = new HashMap<>();
        if (bc.getVersionCourante() == null || bc.getVersionCourante() < 1) return quantites;
        Optional<BcVersion> courante = versionRepo.findByBonCommandeIdOrderByNoVersionDesc(bc.getId()).stream()
                .filter(v -> v.getNoVersion().equals(bc.getVersionCourante())).findFirst();
        courante.ifPresent(v -> v.getLignes().forEach(l -> quantites.put(l.getLigne().getId(), l.getQuantite())));
        return quantites;
    }

    private void mouvement(BrLigne ligne, TypeMouvement type, StatutStock statut, BigDecimal quantite,
            Responsable acteur, String commentaire) {
        // Le schéma impose un seul mouvement par ligne de réception et par statut de stock.
        if (mouvementRepo.existsByBrLigneIdAndStatutStockLibelle(ligne.getId(), statut.getLibelle())) return;
        MouvementStock m = new MouvementStock();
        m.setArticle(ligne.getBcLigne().getArticle()); m.setTypeMouvement(type); m.setStatutStock(statut);
        m.setQuantite(quantite); m.setBrLigne(ligne); m.setResponsable(acteur);
        m.setDateMouvement(LocalDateTime.now()); m.setCommentaire(commentaire);
        mouvementRepo.save(m);
    }

    private BigDecimal valeur(BigDecimal v) { return v == null ? BigDecimal.ZERO : v; }
    private Responsable responsable(Integer id) {
        return responsableRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }
    private StatutBr statutBr(String libelle) {
        return statutBrRepo.findByLibelle(libelle).orElseThrow(() -> new IllegalStateException("Statut BR " + libelle + " non initialisé."));
    }
    private StatutBc statutBc(String libelle) {
        return statutBcRepo.findByLibelle(libelle).orElseThrow(() -> new IllegalStateException("Statut BC " + libelle + " non initialisé."));
    }
    private TypeMouvement typeMouvement(String libelle) {
        return typeMouvementRepo.findByLibelle(libelle).orElseThrow(() -> new IllegalStateException("Type de mouvement " + libelle + " non initialisé."));
    }
    private StatutStock statutStock(String libelle) {
        return statutStockRepo.findByLibelle(libelle).orElseThrow(() -> new IllegalStateException("Statut de stock " + libelle + " non initialisé."));
    }
}
