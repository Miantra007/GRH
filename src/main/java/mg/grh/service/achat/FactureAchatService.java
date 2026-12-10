package mg.grh.service.achat;

import mg.grh.dto.achat.*;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.Year;
import java.util.*;

/**
 * Module 7 : facture fournisseur et rapprochement à 3 pièces.
 *
 * Règle d'or : ne payer que ce qui a été commandé ET réellement accepté.
 * Les 3 pièces comparées ligne par ligne sont le BC (commande demandée),
 * la réception acceptée (commande arrivée) et la facture du fournisseur.
 *
 *  - 7.1 enregistrement de la facture par la comptabilité ;
 *  - 7.2 comparaison ligne par ligne BC / réception acceptée / facture ;
 *  - 7.3 tolérances de prix et de quantité configurables ; au-delà, la facture est bloquée ;
 *  - 7.4 facture non conforme : le paiement est bloqué ;
 *  - 7.5 résolution du litige, exception motivée par la finance, puis comptabilisation ;
 *  - 7.6 calcul HT / TVA / TTC avec des taux et des prix historisés ;
 *  - 7.7 suivi des quantités déjà facturées, pour éviter les doublons de facture.
 */
@Service
public class FactureAchatService {

    private static final int ECHELLE = 2;

    private final FactureFournisseurRepository factureRepo;
    private final FactureLigneRepository factureLigneRepo;
    private final ToleranceFactureRepository toleranceRepo;
    private final BonCommandeRepository bcRepo;
    private final BcLigneRepository bcLigneRepo;
    private final BcVersionRepository versionRepo;
    private final BrLigneRepository brLigneRepo;
    private final BonReceptionRepository brRepo;
    private final StatutRapprochementRepository statutRapprochementRepo;
    private final StatutPaiementRepository statutPaiementRepo;
    private final TauxTvaRepository tvaRepo;
    private final ResponsableRepository responsableRepo;

    public FactureAchatService(FactureFournisseurRepository factureRepo, FactureLigneRepository factureLigneRepo,
            ToleranceFactureRepository toleranceRepo, BonCommandeRepository bcRepo, BcLigneRepository bcLigneRepo,
            BcVersionRepository versionRepo, BrLigneRepository brLigneRepo, BonReceptionRepository brRepo,
            StatutRapprochementRepository statutRapprochementRepo, StatutPaiementRepository statutPaiementRepo,
            TauxTvaRepository tvaRepo, ResponsableRepository responsableRepo) {
        this.factureRepo = factureRepo; this.factureLigneRepo = factureLigneRepo; this.toleranceRepo = toleranceRepo;
        this.bcRepo = bcRepo; this.bcLigneRepo = bcLigneRepo; this.versionRepo = versionRepo; this.brLigneRepo = brLigneRepo;
        this.brRepo = brRepo; this.statutRapprochementRepo = statutRapprochementRepo; this.statutPaiementRepo = statutPaiementRepo;
        this.tvaRepo = tvaRepo; this.responsableRepo = responsableRepo;
    }

    /* ------------------------------------------------------------------ lectures */

    @Transactional(readOnly = true)
    public List<FactureFournisseur> factures() { return factureRepo.findAllByOrderByDateFactureDescIdDesc(); }

    @Transactional(readOnly = true)
    public FactureFournisseur facture(Integer id) {
        return factureRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Facture fournisseur introuvable."));
    }

    @Transactional(readOnly = true)
    public List<FactureFournisseur> facturesFournisseur(Integer fournisseurId) {
        return factureRepo.findByFournisseurIdOrderByDateFactureDescIdDesc(fournisseurId);
    }

    /** Un BC n'est facturable qu'à partir du moment où une réception a été validée (pièce n°2). */
    @Transactional(readOnly = true)
    public List<BonCommande> commandesFacturables() {
        return bcRepo.findAllByOrderByDateBcDesc().stream()
                .filter(bc -> brRepo.existeReceptionValideeAvecBl(bc.getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public boolean aReceptionValideeAvecBl(Integer bcId) { return brRepo.existeReceptionValideeAvecBl(bcId); }

    @Transactional(readOnly = true)
    public List<BonReception> receptionsDuBc(Integer bcId) { return brRepo.findByBonCommandeIdOrderByIdAsc(bcId); }

    /** 7.3 : tolérances en vigueur ; la ligne la plus récente fait foi, sinon tolérance nulle. */
    @Transactional(readOnly = true)
    public ToleranceFacture tolerance() {
        return toleranceRepo.findTopByOrderByDateEffetDescIdDesc().orElseGet(() -> {
            ToleranceFacture defaut = new ToleranceFacture();
            defaut.setTolerancePrixPct(BigDecimal.ZERO);
            defaut.setToleranceQtePct(BigDecimal.ZERO);
            defaut.setDateEffet(LocalDate.now());
            return defaut;
        });
    }

    @Transactional(readOnly = true)
    public List<TauxTva> tauxTva() {
        return tvaRepo.findAll().stream().sorted(Comparator.comparing(TauxTva::getDateDebut).reversed()).toList();
    }

    /**
     * Lignes du BC proposées à la saisie d'une facture, avec la quantité encore facturable
     * (accepté en réception − déjà facturé ailleurs), le prix et le taux de TVA du BC.
     */
    @Transactional(readOnly = true)
    public List<LigneFacturable> lignesFacturables(Integer bcId) {
        BonCommande bc = commande(bcId);
        Map<Integer, BcLigneVersion> version = lignesVersionCourante(bc);
        List<LigneFacturable> lignes = new ArrayList<>();
        for (BcLigne ligne : bcLigneRepo.findByBonCommandeIdOrderByIdAsc(bcId)) {
            BcLigneVersion lv = version.get(ligne.getId());
            lignes.add(new LigneFacturable(ligne,
                    lv == null ? BigDecimal.ZERO : lv.getQuantite(),
                    brLigneRepo.cumulAccepte(ligne.getId()),
                    factureLigneRepo.cumulDejaFacture(ligne.getId(), -1),
                    lv == null ? BigDecimal.ZERO : lv.getPrixUnitaire(),
                    lv == null ? null : lv.getTauxTva()));
        }
        return lignes;
    }

    /**
     * 7.2, 7.3, 7.6 : rapprochement à 3 pièces d'une facture. Calcul pur, sans écriture :
     * c'est la même méthode qui alimente l'écran et la décision de blocage.
     */
    @Transactional(readOnly = true)
    public ResultatRapprochement rapprochement(Integer factureId) {
        return calculer(facture(factureId));
    }

    /* ------------------------------------------------------------------ écritures */

    /** 7.1 et 7.7 : enregistre la facture du fournisseur, sans doublon et sans dépasser le facturable. */
    @Transactional
    public FactureFournisseur enregistrer(Integer comptableId, FactureForm form, String documentPath) {
        if (documentPath == null || documentPath.isBlank()) throw new IllegalArgumentException("Le PDF original de la facture est obligatoire.");
        return enregistrerInterne(form, responsable(comptableId), documentPath, true);
    }

    /** Supplier portal submission: invoice belongs to the authenticated supplier's BC and may arrive before the BR. */
    @Transactional
    public FactureFournisseur enregistrerFournisseur(Integer fournisseurId, FactureForm form, String documentPath) {
        if (form == null || form.getBcId() == null) throw new IllegalArgumentException("Le bon de commande est obligatoire.");
        BonCommande bc = commande(form.getBcId());
        if (bc.getFournisseur() == null || !bc.getFournisseur().getId().equals(fournisseurId))
            throw new SecurityException("Ce bon de commande n'appartient pas au fournisseur connecté.");
        if (bc.getDateEnvoi() == null) throw new IllegalStateException("Le bon de commande n'a pas encore été envoyé au fournisseur.");
        if (documentPath == null || documentPath.isBlank()) throw new IllegalArgumentException("Le PDF original de la facture est obligatoire.");
        enregistrerInterne(form, null, documentPath, false);
        return factureRepo.findByFournisseurIdOrderByDateFactureDescIdDesc(fournisseurId).stream()
                .filter(f -> f.getNumeroFacture().equals(form.getNumeroFacture().trim())).findFirst()
                .orElseThrow(() -> new IllegalStateException("La facture fournisseur n'a pas pu être retrouvée."));
    }

    private FactureFournisseur enregistrerInterne(FactureForm form, Responsable comptable, String documentPath, boolean receptionObligatoire) {
        if (form == null || form.getBcId() == null) throw new IllegalArgumentException("Le bon de commande est obligatoire.");
        BonCommande bc = commande(form.getBcId());
        if (receptionObligatoire && !brRepo.existeReceptionValideeAvecBl(bc.getId()))
            throw new IllegalStateException("Aucune réception validée avec son bon de livraison sur ce BC : il n'y a rien de facturable.");
        if (form.getNumeroFacture() == null || form.getNumeroFacture().isBlank())
            throw new IllegalArgumentException("Le numéro de la facture du fournisseur est obligatoire.");
        String numero = form.getNumeroFacture().trim();
        if (numero.length() > 50) throw new IllegalArgumentException("Le numéro de facture est limité à 50 caractères.");
        // 7.7 : pas deux fois la même facture du même fournisseur
        if (factureRepo.existsByFournisseurIdAndNumeroFacture(bc.getFournisseur().getId(), numero))
            throw new IllegalStateException("La facture " + numero + " de ce fournisseur est déjà enregistrée.");
        if (form.getDateFacture() == null) throw new IllegalArgumentException("La date de la facture est obligatoire.");
        if (form.getDateFacture().isAfter(LocalDate.now()))
            throw new IllegalArgumentException("La date de la facture ne peut pas être dans le futur.");
        if (form.getDateEcheance() != null && form.getDateEcheance().isBefore(form.getDateFacture()))
            throw new IllegalArgumentException("L'échéance ne peut pas précéder la date de la facture.");

        Map<Integer, BcLigneVersion> version = lignesVersionCourante(bc);
        Map<Integer, BcLigne> lignesBc = new LinkedHashMap<>();
        for (BcLigne l : bcLigneRepo.findByBonCommandeIdOrderByIdAsc(bc.getId())) lignesBc.put(l.getId(), l);

        FactureFournisseur facture = new FactureFournisseur();
        // numéro provisoire : numero_interne est en VARCHAR(30), un UUID complet ne tiendrait pas
        facture.setNumeroInterne("TMP-" + UUID.randomUUID().toString().substring(0, 20));
        facture.setNumeroFacture(numero);
        facture.setFournisseur(bc.getFournisseur());
        facture.setBonCommande(bc);
        facture.setDateFacture(form.getDateFacture());
        facture.setDateEcheance(form.getDateEcheance());
        facture.setComptable(comptable);
        facture.setDocumentPath(documentPath);
        facture.setStatutRapprochement(statutRapprochement("A_RAPPROCHER"));
        facture.setStatutPaiement(statutPaiement("A_PAYER"));
        facture.setAnnulee(false);
        facture = factureRepo.saveAndFlush(facture);
        facture.setNumeroInterne("FA-" + Year.now().getValue() + "-" + String.format("%05d", facture.getId()));

        Set<Integer> vues = new HashSet<>();
        for (FactureForm.Ligne saisie : form.getLignes()) {
            if (saisie == null || saisie.getBcLigneId() == null || !saisie.isFacturee()) continue;
            BigDecimal quantite = saisie.getQuantiteFacturee();
            if (quantite == null || quantite.signum() <= 0)
                throw new IllegalArgumentException("Une ligne facturée doit porter une quantité strictement positive.");
            BcLigne ligne = lignesBc.get(saisie.getBcLigneId());
            if (ligne == null) throw new IllegalArgumentException("Une ligne facturée n'appartient pas à ce bon de commande.");
            if (!vues.add(ligne.getId())) throw new IllegalArgumentException("La même ligne de commande est facturée deux fois.");
            BcLigneVersion lv = version.get(ligne.getId());
            if (lv == null) throw new IllegalStateException("La ligne " + ligne.getArticle().getDesignation()
                    + " est absente de la version courante du BC.");
            BigDecimal prix = saisie.getPrixUnitaire() == null ? lv.getPrixUnitaire() : saisie.getPrixUnitaire();
            if (prix.signum() < 0) throw new IllegalArgumentException("Le prix unitaire facturé ne peut pas être négatif.");
            if (!receptionObligatoire) {
                BigDecimal dejaSoumise = factureLigneRepo.cumulDejaFacture(ligne.getId(), -1);
                BigDecimal commandee = lv.getQuantite();
                if (quantite.add(dejaSoumise).compareTo(commandee) > 0)
                    throw new IllegalArgumentException("La quantité facturée dépasse la quantité restante du bon de commande pour " + ligne.getArticle().getDesignation() + ".");
            }
            // 7.6 : taux de TVA figé sur la ligne, pour conserver l'historique
            TauxTva tva = saisie.getTauxTvaId() == null ? lv.getTauxTva()
                    : tvaRepo.findById(saisie.getTauxTvaId()).orElseThrow(() -> new ResourceNotFoundException("Taux de TVA introuvable."));
            if (tva.getDateDebut().isAfter(form.getDateFacture())
                    || (tva.getDateFin() != null && tva.getDateFin().isBefore(form.getDateFacture())))
                throw new IllegalArgumentException("Le taux de TVA sélectionné n'était pas en vigueur à la date de facture.");

            FactureLigne fl = new FactureLigne();
            fl.setFacture(facture); fl.setBonCommande(bc); fl.setBcLigne(ligne);
            fl.setQuantiteFacturee(quantite); fl.setPrixUnitaire(prix);
            fl.setTauxTva(tva); fl.setTauxTvaApplique(tva.getTaux());
            facture.getLignes().add(fl);
        }
        if (facture.getLignes().isEmpty()) throw new IllegalArgumentException("Sélectionnez au moins une ligne à facturer.");
        return factureRepo.save(facture);
    }

    /**
     * 7.2 à 7.4 : lance le rapprochement et enregistre le résultat.
     * Facture conforme → CONFORME, elle devient payable. Sinon → BLOQUEE avec le motif,
     * et le paiement reste bloqué (règle d'or du module 7).
     */
    @Transactional
    public boolean rapprocher(Integer factureId, Integer acteurId) {
        FactureFournisseur facture = facture(factureId);
        if (!aReceptionValideeAvecBl(facture.getBonCommande().getId()))
            throw new IllegalStateException("Le rapprochement attend un bon de réception validé, lié au BL fournisseur.");
        if (Boolean.TRUE.equals(facture.getAnnulee())) throw new IllegalStateException("Cette facture est annulée.");
        if (facture.estException())
            throw new IllegalStateException("Cette facture a été passée en exception motivée : un nouveau rapprochement n'est plus possible.");
        if (!"A_PAYER".equals(facture.getStatutPaiement().getLibelle()))
            throw new IllegalStateException("Cette facture a déjà reçu un règlement : le rapprochement ne peut plus être rejoué.");
        responsable(acteurId);
        ResultatRapprochement resultat = calculer(facture);
        if (resultat.isConforme()) {
            facture.setStatutRapprochement(statutRapprochement("CONFORME"));
            facture.setMotifBlocage(null);
        } else {
            facture.setStatutRapprochement(statutRapprochement("BLOQUEE"));
            facture.setMotifBlocage(tronquer(resultat.getMotifBlocage(), 255));
        }
        factureRepo.save(facture);
        return resultat.isConforme();
    }

    /**
     * 7.5 : la finance résout le litige en autorisant une exception motivée.
     * La facture devient comptabilisable et payable malgré l'écart constaté.
     */
    @Transactional
    public void autoriserException(Integer factureId, Integer financeId, String motif) {
        FactureFournisseur facture = facture(factureId);
        if (Boolean.TRUE.equals(facture.getAnnulee())) throw new IllegalStateException("Cette facture est annulée.");
        if (!facture.estBloquee()) throw new IllegalStateException("Seule une facture bloquée peut faire l'objet d'une exception.");
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif de l'exception est obligatoire.");
        if (motif.length() > 255) throw new IllegalArgumentException("Le motif de l'exception est limité à 255 caractères.");
        if (facture.getComptable().getId().equals(financeId))
            throw new SecurityException("L'exception doit être autorisée par un autre acteur que le comptable qui a saisi la facture.");
        facture.setStatutRapprochement(statutRapprochement("EXCEPTION"));
        facture.setRespException(responsable(financeId));
        facture.setMotifException(motif.trim());
        factureRepo.save(facture);
    }

    /**
     * 7.5 : autre issue du litige — la facture est rejetée au fournisseur.
     * Elle est annulée et libère la quantité facturable pour une facture corrigée.
     */
    @Transactional
    public void annuler(Integer factureId, Integer acteurId, String motif) {
        FactureFournisseur facture = facture(factureId);
        if (Boolean.TRUE.equals(facture.getAnnulee())) throw new IllegalStateException("Cette facture est déjà annulée.");
        if (!"A_PAYER".equals(facture.getStatutPaiement().getLibelle()))
            throw new IllegalStateException("Une facture déjà réglée, même partiellement, ne peut pas être annulée.");
        if (motif == null || motif.isBlank()) throw new IllegalArgumentException("Le motif de l'annulation est obligatoire.");
        responsable(acteurId);
        facture.setAnnulee(true);
        facture.setStatutRapprochement(statutRapprochement("BLOQUEE"));
        facture.setMotifBlocage(tronquer("Facture rejetée au fournisseur : " + motif.trim(), 255));
        factureRepo.save(facture);
    }

    /** 7.3 : enregistre de nouvelles tolérances ; les précédentes restent dans l'historique. */
    @Transactional
    public void enregistrerTolerance(Integer acteurId, ToleranceFactureForm form) {
        if (form == null || form.getTolerancePrixPct() == null || form.getToleranceQtePct() == null)
            throw new IllegalArgumentException("Les deux tolérances sont obligatoires.");
        if (form.getTolerancePrixPct().signum() < 0 || form.getToleranceQtePct().signum() < 0)
            throw new IllegalArgumentException("Les tolérances ne peuvent pas être négatives.");
        if (form.getTolerancePrixPct().compareTo(BigDecimal.valueOf(100)) > 0
                || form.getToleranceQtePct().compareTo(BigDecimal.valueOf(100)) > 0)
            throw new IllegalArgumentException("Une tolérance supérieure à 100 % n'a pas de sens.");
        ToleranceFacture t = new ToleranceFacture();
        t.setTolerancePrixPct(form.getTolerancePrixPct());
        t.setToleranceQtePct(form.getToleranceQtePct());
        t.setDateEffet(LocalDate.now());
        t.setResponsable(responsable(acteurId));
        toleranceRepo.save(t);
    }

    /* ------------------------------------------------------------------ rapprochement */

    private ResultatRapprochement calculer(FactureFournisseur facture) {
        ToleranceFacture tolerance = tolerance();
        BigDecimal tolPrix = tolerance.getTolerancePrixPct();
        BigDecimal tolQte = tolerance.getToleranceQtePct();
        Map<Integer, BcLigneVersion> version = lignesVersionCourante(facture.getBonCommande());

        List<LigneRapprochement> lignes = new ArrayList<>();
        BigDecimal totalHt = BigDecimal.ZERO, totalTva = BigDecimal.ZERO, totalFacture = BigDecimal.ZERO, totalBloque = BigDecimal.ZERO;
        List<String> motifs = new ArrayList<>();

        for (FactureLigne fl : facture.getLignes()) {
            Integer bcLigneId = fl.getBcLigne().getId();
            String article = fl.getBcLigne().getArticle().getDesignation();
            BcLigneVersion lv = version.get(bcLigneId);
            BigDecimal qteCommandee = lv == null ? BigDecimal.ZERO : lv.getQuantite();
            BigDecimal prixBc = lv == null ? BigDecimal.ZERO : lv.getPrixUnitaire();
            BigDecimal tauxTvaBc = lv == null || lv.getTauxTva() == null ? BigDecimal.ZERO : lv.getTauxTva().getTaux();
            // pièce n°2 : ce qui est réellement arrivé ET accepté
            BigDecimal qteAcceptee = brLigneRepo.cumulAccepte(bcLigneId);
            // 7.7 : ce que les autres factures du BC consomment déjà
            BigDecimal dejaFacturee = factureLigneRepo.cumulDejaFacture(bcLigneId, facture.getId());
            BigDecimal facturable = qteAcceptee.subtract(dejaFacturee).max(BigDecimal.ZERO);
            BigDecimal facturee = fl.getQuantiteFacturee();
            boolean alerteTva = fl.getTauxTvaApplique().compareTo(tauxTvaBc) != 0;

            // --- écart de quantité (7.2 / 7.3)
            BigDecimal ecartQte = facturee.subtract(facturable);
            boolean alerteQte;
            if (ecartQte.signum() <= 0) alerteQte = false;
            else if (facturable.signum() == 0) alerteQte = true;
            else alerteQte = pourcentage(ecartQte, facturable).compareTo(tolQte) > 0;

            // --- écart de prix (7.2 / 7.3)
            BigDecimal ecartPrix = fl.getPrixUnitaire().subtract(prixBc);
            BigDecimal ecartPrixPct;
            boolean alertePrix;
            if (ecartPrix.signum() <= 0) { ecartPrixPct = prixBc.signum() == 0 ? BigDecimal.ZERO : pourcentage(ecartPrix, prixBc); alertePrix = false; }
            else if (prixBc.signum() == 0) { ecartPrixPct = BigDecimal.valueOf(100); alertePrix = true; }
            else { ecartPrixPct = pourcentage(ecartPrix, prixBc); alertePrix = ecartPrixPct.compareTo(tolPrix) > 0; }

            // --- 7.6 : part facturable, part bloquée, HT et TVA
            BigDecimal qteRetenue = facturee.min(facturable).max(BigDecimal.ZERO);
            BigDecimal prixRetenu = alertePrix ? prixBc : fl.getPrixUnitaire();
            BigDecimal montantHt = arrondi(qteRetenue.multiply(prixRetenu));
            BigDecimal montantLigneFacture = arrondi(facturee.multiply(fl.getPrixUnitaire()));
            BigDecimal montantBloque = montantLigneFacture.subtract(montantHt).max(BigDecimal.ZERO);
            BigDecimal montantTva = arrondi(montantHt.multiply(fl.getTauxTvaApplique()).divide(BigDecimal.valueOf(100), 6, RoundingMode.HALF_UP));

            String motif = null;
            if (alerteQte) motif = article + " : " + normaliser(ecartQte) + " facturée(s) en trop (acceptée(s) "
                    + normaliser(qteAcceptee) + ", déjà facturée(s) " + normaliser(dejaFacturee) + ")";
            if (alertePrix) {
                String prix = article + " : prix facturé " + normaliser(fl.getPrixUnitaire()) + " contre " + normaliser(prixBc)
                        + " au BC (écart " + normaliser(ecartPrixPct) + " % > tolérance " + normaliser(tolPrix) + " %)";
                motif = motif == null ? prix : motif + " ; " + prix;
            }
            if (alerteTva) {
                String tva = article + " : TVA facturée " + normaliser(fl.getTauxTvaApplique())
                        + " % contre " + normaliser(tauxTvaBc) + " % au BC";
                motif = motif == null ? tva : motif + " ; " + tva;
            }
            if (motif != null) motifs.add(motif);

            lignes.add(new LigneRapprochement(fl, qteCommandee, qteAcceptee, dejaFacturee, facturable, prixBc,
                    ecartQte, ecartPrix, ecartPrixPct, alerteQte, alertePrix, montantHt, montantTva, montantBloque, motif));

            totalHt = totalHt.add(montantHt); totalTva = totalTva.add(montantTva);
            totalFacture = totalFacture.add(montantLigneFacture); totalBloque = totalBloque.add(montantBloque);
        }

        boolean conforme = motifs.isEmpty() && !facture.getLignes().isEmpty();
        String motifBlocage = motifs.isEmpty() ? null
                : "Rapprochement non conforme sur " + motifs.size() + " ligne(s) : " + String.join(" ; ", motifs) + ".";
        return new ResultatRapprochement(lignes, arrondi(totalHt), arrondi(totalTva), arrondi(totalHt.add(totalTva)),
                arrondi(totalFacture), arrondi(totalBloque), tolPrix, tolQte, conforme, motifBlocage);
    }

    /* ------------------------------------------------------------------ utilitaires */

    private BonCommande commande(Integer bcId) {
        return bcRepo.findById(bcId).orElseThrow(() -> new ResourceNotFoundException("Bon de commande introuvable."));
    }

    /** Lignes de la version courante (dernière version approuvée) du BC : prix et TVA convenus. */
    private Map<Integer, BcLigneVersion> lignesVersionCourante(BonCommande bc) {
        Map<Integer, BcLigneVersion> lignes = new HashMap<>();
        if (bc.getVersionCourante() == null || bc.getVersionCourante() < 1) return lignes;
        versionRepo.findByBonCommandeIdOrderByNoVersionDesc(bc.getId()).stream()
                .filter(v -> v.getNoVersion().equals(bc.getVersionCourante())).findFirst()
                .ifPresent(v -> v.getLignes().forEach(l -> lignes.put(l.getLigne().getId(), l)));
        return lignes;
    }

    private BigDecimal pourcentage(BigDecimal part, BigDecimal base) {
        return part.multiply(BigDecimal.valueOf(100)).divide(base, ECHELLE, RoundingMode.HALF_UP);
    }
    private BigDecimal arrondi(BigDecimal v) { return v.setScale(ECHELLE, RoundingMode.HALF_UP); }
    private String normaliser(BigDecimal v) { return v.stripTrailingZeros().toPlainString(); }
    private String tronquer(String v, int max) { return v == null || v.length() <= max ? v : v.substring(0, max - 3) + "..."; }
    private Responsable responsable(Integer id) {
        return responsableRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }
    private StatutRapprochement statutRapprochement(String libelle) {
        return statutRapprochementRepo.findByLibelle(libelle)
                .orElseThrow(() -> new IllegalStateException("Statut de rapprochement " + libelle + " non initialisé."));
    }
    private StatutPaiement statutPaiement(String libelle) {
        return statutPaiementRepo.findByLibelle(libelle)
                .orElseThrow(() -> new IllegalStateException("Statut de paiement " + libelle + " non initialisé."));
    }
}
