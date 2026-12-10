package mg.grh.service.achat;

import mg.grh.dto.achat.DevisForm;
import mg.grh.dto.achat.LigneAConsulter;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.model.achat.ref.*;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Étapes 4, 5 et 6 :
 *  - consultation des comptes fournisseurs (responsable de rôle « Fournisseur ») et saisie des devis ;
 *  - analyse comparative figée : écarts de prix / livraison / paiement, seuils de tolérance, score multicritère ;
 *  - décision de la Direction générale (le meilleur score n'est qu'une recommandation).
 *
 * La table decision_achat ne peut pas être créée par le schéma fourni (colonne id_decision déclarée deux fois) :
 * la décision est donc historisée dans historique_achat (décideur, date, devis retenu, motif) et portée par
 * consultation.statut + consultation_fournisseur.statut (SELECTIONNE / NON_RETENU).
 */
@Service
public class ConsultationAchatService {

    public static final String ENTITE = "CONSULTATION";
    public static final String ROLE_FOURNISSEUR = "Fournisseur";
    public static final int NB_MIN_FOURNISSEURS = 3;
    private static final BigDecimal CENT = BigDecimal.valueOf(100);

    private final ConsultationRepository consultations;
    private final ConsultationFournisseurRepository invitations;
    private final DevisFournisseurRepository devisRepo;
    private final DemandeAchatRepository demandes;
    private final BcLigneRepository bcLignes;
    private final BonCommandeRepository bonsCommande;
    private final CritereComparaisonRepository criteres;
    private final SeuilCritereRepository seuils;
    private final AnalyseComparativeRepository analyses;
    private final ResponsableRepository responsables;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;

    public ConsultationAchatService(ConsultationRepository consultations, ConsultationFournisseurRepository invitations,
            DevisFournisseurRepository devisRepo, DemandeAchatRepository demandes, BcLigneRepository bcLignes,
            BonCommandeRepository bonsCommande, CritereComparaisonRepository criteres, SeuilCritereRepository seuils,
            AnalyseComparativeRepository analyses, ResponsableRepository responsables, ReferenceAchatService refs,
            JournalAchatService journal) {
        this.consultations = consultations; this.invitations = invitations; this.devisRepo = devisRepo; this.demandes = demandes;
        this.bcLignes = bcLignes; this.bonsCommande = bonsCommande; this.criteres = criteres; this.seuils = seuils;
        this.analyses = analyses; this.responsables = responsables; this.refs = refs; this.journal = journal;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public Consultation consultation(Long id) {
        return consultations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Consultation introuvable."));
    }

    @Transactional(readOnly = true)
    public ConsultationFournisseur invitation(Long id) {
        return invitations.findById(id).orElseThrow(() -> new ResourceNotFoundException("Invitation fournisseur introuvable."));
    }

    @Transactional(readOnly = true)
    public DevisFournisseur devis(Long id) {
        return devisRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Devis introuvable."));
    }

    @Transactional(readOnly = true)
    public List<Consultation> consultations() { return consultations.findAllByOrderByDateCreationDesc(); }

    @Transactional(readOnly = true)
    public List<Consultation> consultationsDe(Long daId) { return consultations.findByDemandeIdOrderByDateCreationDesc(daId); }

    /** Comptes de la table responsable dont le rôle est « Fournisseur ». */
    @Transactional(readOnly = true)
    public List<Responsable> fournisseurs() { return responsables.findByRoleLibelleOrderByEmailAsc(ROLE_FOURNISSEUR); }

    /** Quantité d'une ligne de DA restant à commander : à acheter - déjà commandée sur des BC non annulés. */
    @Transactional(readOnly = true)
    public BigDecimal resteACommander(DaLigne l) {
        BigDecimal commandee = bcLignes.actives(l.getId()).stream().map(BcLigne::getQuantite).reduce(BigDecimal.ZERO, BigDecimal::add);
        return l.getQuantiteAAcheter().subtract(commandee).max(BigDecimal.ZERO);
    }

    @Transactional(readOnly = true)
    public List<LigneAConsulter> lignesAConsulter(DemandeAchat da) {
        return da.getLignes().stream().map(l -> new LigneAConsulter(l, resteACommander(l)))
                .filter(l -> l.getQuantite().signum() > 0).toList();
    }

    /** Une consultation est « en attente » si elle est ouverte, ou terminée sans BC actif pour le devis retenu. */
    @Transactional(readOnly = true)
    public boolean aConsultationEnAttente(Long daId) {
        return consultations.findByDemandeIdOrderByDateCreationDesc(daId).stream().anyMatch(c ->
                c.estStatut("EN_COURS") || (c.estStatut("TERMINEE") && devisRetenu(c)
                        .map(d -> !bonsCommande.existsByDevisIdAndStatutCodeNot(d.getId(), "ANNULE")).orElse(false)));
    }

    /** DA en traitement achat ayant encore une quantité à commander et aucune consultation en attente. */
    @Transactional(readOnly = true)
    public List<DemandeAchat> demandesAConsulter() {
        return demandes.findByStatutCodeOrderByDateSoumissionAsc("EN_TRAITEMENT_ACHAT").stream()
                .filter(da -> !lignesAConsulter(da).isEmpty() && !aConsultationEnAttente(da.getId())).toList();
    }

    @Transactional(readOnly = true)
    public Optional<DevisFournisseur> devisRetenu(Consultation c) {
        return c.getFournisseurs().stream().filter(f -> f.estStatut("SELECTIONNE") && f.getDevis() != null)
                .map(ConsultationFournisseur::getDevis).findFirst();
    }

    @Transactional(readOnly = true)
    public Optional<AnalyseComparative> analyseValidee(Long consultationId) {
        return analyses.findFirstByConsultationIdAndStatutCodeOrderByDateAnalyseDescIdDesc(consultationId, "VALIDEE");
    }

    /** Consultations ouvertes dont l'analyse a été transmise : décision attendue de la DG. */
    @Transactional(readOnly = true)
    public List<Consultation> aDecider() {
        return consultations.findAllByOrderByDateCreationDesc().stream()
                .filter(c -> c.estStatut("EN_COURS") && analyseValidee(c.getId()).isPresent()).toList();
    }

    @Transactional(readOnly = true)
    public List<ConsultationFournisseur> invitationsDuFournisseur(Integer fournisseurId) {
        return invitations.findByFournisseurIdOrderByConsultationDateCreationDesc(fournisseurId);
    }

    // ------------------------------------------------------------------ étape 4 : consultation

    @Transactional
    public Consultation creer(Long daId, List<Integer> fournisseurIds, String commentaire, Integer acheteurId) {
        DemandeAchat da = demandes.findById(daId).orElseThrow(() -> new ResourceNotFoundException("Demande d'achat introuvable."));
        if (!da.estStatut("EN_TRAITEMENT_ACHAT")) throw new IllegalStateException("Contrôlez d'abord le stock de cette DA approuvée.");
        if (lignesAConsulter(da).isEmpty()) throw new IllegalStateException("Aucune quantité à acheter : le stock couvre le besoin.");
        if (aConsultationEnAttente(daId)) throw new IllegalStateException("Une consultation est déjà en cours pour cette DA.");
        if (fournisseurIds == null || fournisseurIds.isEmpty()) throw new IllegalArgumentException("Sélectionnez au moins un fournisseur.");
        Consultation c = new Consultation();
        c.setNumero(NumeroAchat.temporaire());
        c.setDemande(da);
        c.setAcheteur(responsable(acheteurId));
        c.setStatut(refs.ref(StatutConsultation.class, "EN_COURS"));
        c.setCommentaire(commentaire == null || commentaire.isBlank() ? null : commentaire.trim());
        c = consultations.saveAndFlush(c);
        c.setNumero(NumeroAchat.numero("CONS", c.getId()));
        for (Integer f : new LinkedHashSet<>(fournisseurIds)) inviter(c, f);
        consultations.save(c);
        journal.historiser(ENTITE, c.getId(), "CREATION", acheteurId, "Consultation pour " + da.getNumero() + ", "
                + c.getFournisseurs().size() + " fournisseur(s) invité(s)");
        return c;
    }

    @Transactional
    public void ajouterFournisseur(Long consultationId, Integer fournisseurId, Integer acheteurId) {
        Consultation c = consultation(consultationId);
        if (!c.estStatut("EN_COURS")) throw new IllegalStateException("La consultation n'est plus ouverte.");
        if (invitations.existsByConsultationIdAndFournisseurId(consultationId, fournisseurId))
            throw new IllegalArgumentException("Ce fournisseur est déjà consulté.");
        inviter(c, fournisseurId);
        consultations.save(c);
        journal.historiser(ENTITE, consultationId, "INVITATION", acheteurId, "Fournisseur ajouté : " + responsable(fournisseurId).getEmail());
    }

    private void inviter(Consultation c, Integer fournisseurId) {
        Responsable f = fournisseur(fournisseurId);
        ConsultationFournisseur cf = new ConsultationFournisseur();
        cf.setConsultation(c);
        cf.setFournisseur(f);
        cf.setDateInvitation(LocalDateTime.now());
        cf.setStatut(refs.ref(StatutConsultationFournisseur.class, "INVITE"));
        c.getFournisseurs().add(cf);
        journal.notifierFournisseur(f.getId(), "Demande de devis " + c.getNumero(),
                "Vous êtes invité à déposer votre devis pour la consultation " + c.getNumero() + ".", "/achat/fournisseur/consultations");
    }

    /** Enregistre un devis : retranscrit par le Directeur Achat (PDF original joint) ou déposé par le fournisseur. */
    @Transactional
    public DevisFournisseur enregistrerDevis(Long invitationId, DevisForm form, String pdf, Integer auteurId, boolean parFournisseur) {
        ConsultationFournisseur cf = invitation(invitationId);
        Consultation c = cf.getConsultation();
        if (!c.estStatut("EN_COURS")) throw new IllegalStateException("La consultation n'est plus ouverte.");
        if (cf.getDevis() != null) throw new IllegalStateException("Un devis est déjà enregistré pour ce fournisseur (le devis reçu n'est pas modifiable).");
        if (cf.estStatut("REFUSE")) throw new IllegalStateException("Ce fournisseur a décliné la consultation.");
        if (analyseValidee(c.getId()).isPresent()) throw new IllegalStateException("L'analyse a déjà été transmise à la DG.");
        if (form.getDateDevis() == null) throw new IllegalArgumentException("La date du devis est obligatoire.");
        if (form.getDateValidite() != null && form.getDateValidite().isBefore(form.getDateDevis()))
            throw new IllegalArgumentException("La date de validité doit suivre la date du devis.");
        if (form.getDelaiLivraisonJours() == null || form.getDelaiLivraisonJours() < 0
                || form.getDelaiPaiementJours() == null || form.getDelaiPaiementJours() < 0)
            throw new IllegalArgumentException("Les délais de livraison et de paiement (en jours, ≥ 0) sont obligatoires.");
        if (form.getFraisLivraison() != null && form.getFraisLivraison().signum() < 0)
            throw new IllegalArgumentException("Les frais ne peuvent pas être négatifs.");
        if (pdf == null) throw new IllegalArgumentException("Le PDF original du devis est obligatoire.");

        Map<Long, LigneAConsulter> lignes = new HashMap<>();
        lignesAConsulter(c.getDemande()).forEach(l -> lignes.put(l.getLigne().getId(), l));
        DevisFournisseur d = new DevisFournisseur();
        d.setConsultationFournisseur(cf);
        d.setNumeroDevis(form.getNumeroDevis() == null || form.getNumeroDevis().isBlank() ? null : form.getNumeroDevis().trim());
        d.setDateDevis(form.getDateDevis());
        d.setDateValidite(form.getDateValidite());
        d.setDelaiLivraisonJours(form.getDelaiLivraisonJours());
        d.setDelaiPaiementJours(form.getDelaiPaiementJours());
        d.setFraisLivraison(form.getFraisLivraison() == null ? BigDecimal.ZERO : form.getFraisLivraison());
        d.setConditions(form.getConditions() == null || form.getConditions().isBlank() ? null : form.getConditions().trim());
        d.setFichierPdf(pdf);
        for (DevisForm.Ligne s : form.getLignes()) {
            if (s == null || s.getDaLigneId() == null || s.getPrixUnitaire() == null) continue;
            LigneAConsulter l = lignes.get(s.getDaLigneId());
            if (l == null) throw new IllegalArgumentException("Ligne de devis hors du périmètre de la consultation.");
            if (s.getPrixUnitaire().signum() < 0 || (s.getTauxTva() != null && s.getTauxTva().signum() < 0))
                throw new IllegalArgumentException("Prix et TVA doivent être positifs.");
            DevisLigne dl = new DevisLigne();
            dl.setDevis(d);
            dl.setDaLigne(l.getLigne());
            dl.setQuantite(l.getQuantite());
            dl.setPrixUnitaire(s.getPrixUnitaire());
            dl.setTauxTva(s.getTauxTva() == null ? BigDecimal.ZERO : s.getTauxTva());
            d.getLignes().add(dl);
        }
        if (d.getLignes().isEmpty()) throw new IllegalArgumentException("Saisissez le prix d'au moins une ligne.");
        d = devisRepo.save(d);
        cf.setDevis(d);
        cf.setStatut(refs.ref(StatutConsultationFournisseur.class, "A_REPONDU"));
        invitations.save(cf);
        journal.historiser(ENTITE, c.getId(), "DEVIS_RECU", auteurId, "Devis " + (d.getNumeroDevis() == null ? "" : d.getNumeroDevis() + " ")
                + "de " + cf.getFournisseur().getEmail() + (parFournisseur ? " déposé sur le portail" : " retranscrit par le Directeur Achat")
                + " : " + d.getMontantTotal().toPlainString() + " Ar");
        if (parFournisseur) journal.notifierDirecteurAchat("Devis reçu pour " + c.getNumero(),
                cf.getFournisseur().getEmail() + " a déposé son devis.", "/achat/consultations/" + c.getId());
        return d;
    }

    @Transactional
    public void changerStatutInvitation(Long invitationId, String statut, Integer auteurId, String commentaire) {
        ConsultationFournisseur cf = invitation(invitationId);
        if (!cf.getConsultation().estStatut("EN_COURS")) throw new IllegalStateException("La consultation n'est plus ouverte.");
        if (cf.getDevis() != null) throw new IllegalStateException("Ce fournisseur a déjà répondu.");
        cf.setStatut(refs.ref(StatutConsultationFournisseur.class, statut));
        invitations.save(cf);
        journal.historiser(ENTITE, cf.getConsultation().getId(), "FOURNISSEUR_" + statut, auteurId,
                cf.getFournisseur().getEmail() + (commentaire == null || commentaire.isBlank() ? "" : " : " + commentaire.trim()));
        if ("REFUSE".equals(statut)) journal.notifierDirecteurAchat("Consultation " + cf.getConsultation().getNumero() + " déclinée",
                cf.getFournisseur().getEmail() + " ne remet pas d'offre.", "/achat/consultations/" + cf.getConsultation().getId());
    }

    // ------------------------------------------------------------------ étape 5 : analyse comparative

    @Transactional
    public AnalyseComparative analyser(Long consultationId, String commentaire, Integer createurId) {
        Consultation c = consultation(consultationId);
        if (!c.estStatut("EN_COURS")) throw new IllegalStateException("La consultation n'est plus ouverte.");
        List<DevisFournisseur> offres = c.getFournisseurs().stream().map(ConsultationFournisseur::getDevis).filter(Objects::nonNull).toList();
        if (offres.isEmpty()) throw new IllegalStateException("Aucun devis reçu : impossible de comparer.");
        if (offres.size() < NB_MIN_FOURNISSEURS && (commentaire == null || commentaire.isBlank()))
            throw new IllegalArgumentException("Moins de " + NB_MIN_FOURNISSEURS + " offres : la justification est obligatoire.");

        // Les analyses précédentes restent conservées pour audit mais ne sont plus la référence.
        analyses.findByConsultationIdOrderByDateAnalyseDescIdDesc(consultationId).stream()
                .filter(a -> !a.getStatut().est("ANNULEE"))
                .forEach(a -> a.setStatut(refs.ref(StatutAnalyse.class, "ANNULEE")));

        AnalyseComparative a = new AnalyseComparative();
        a.setConsultation(c);
        a.setCreateur(responsable(createurId));
        a.setStatut(refs.ref(StatutAnalyse.class, "VALIDEE"));
        a.setCommentaire(commentaire == null || commentaire.isBlank() ? null : commentaire.trim());

        Set<Long> perimetre = new HashSet<>();
        lignesAConsulter(c.getDemande()).forEach(l -> perimetre.add(l.getLigne().getId()));
        List<CritereComparaison> actifs = criteres.findByActifTrueOrderByIdAsc().stream()
                .filter(k -> List.of("PRIX", "LIVRAISON", "PAIEMENT").contains(k.getCode())).toList();
        if (actifs.isEmpty()) throw new IllegalStateException("Aucun critère de comparaison actif.");
        BigDecimal sommePoids = actifs.stream().map(CritereComparaison::getPoids).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (sommePoids.signum() <= 0) throw new IllegalStateException("La somme des pondérations doit être positive.");

        Map<Long, BigDecimal> scores = new HashMap<>();
        Map<Long, Integer> depassements = new HashMap<>();
        for (CritereComparaison k : actifs) {
            SeuilCritere seuil = seuils.enVigueur(k.getCode(), LocalDate.now()).stream().findFirst().orElse(null);
            Map<Long, BigDecimal> valeurs = new LinkedHashMap<>();
            for (DevisFournisseur d : offres) valeurs.put(d.getId(), valeur(k.getCode(), d));
            BigDecimal min = valeurs.values().stream().min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
            BigDecimal max = valeurs.values().stream().max(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
            BigDecimal reference = "PAIEMENT".equals(k.getCode()) ? max : min;

            AnalyseComparativeCritere snap = new AnalyseComparativeCritere();
            snap.setAnalyse(a);
            snap.setCodeCritere(k.getCode());
            snap.setPoidsApplique(k.getPoids());
            snap.setSeuilApplique(seuil == null ? null : seuil.getValeurSeuil());
            snap.setUnite(seuil == null ? null : seuil.getUnite());
            snap.setValeurReference(reference);
            a.getCriteres().add(snap);

            for (DevisFournisseur d : offres) {
                BigDecimal v = valeurs.get(d.getId());
                EvaluationDevis e = new EvaluationDevis();
                e.setAnalyse(a);
                e.setDevis(d);
                e.setCodeCritere(k.getCode());
                e.setValeurComparee(v);
                BigDecimal ecart;
                BigDecimal note;
                switch (k.getCode()) {
                    case "PRIX" -> {
                        ecart = v.subtract(min);
                        e.setEcartPourcentage(min.signum() > 0 ? ecart.multiply(CENT).divide(min, 3, RoundingMode.HALF_UP)
                                : (ecart.signum() == 0 ? BigDecimal.ZERO : null));
                        note = v.signum() == 0 ? CENT : min.multiply(CENT).divide(v, 2, RoundingMode.HALF_UP);
                        if (!perimetre.equals(lignesDevis(d)))
                            e.setCommentaire("Périmètre partiel : le devis ne couvre pas toutes les lignes, montants non directement équivalents.");
                    }
                    case "LIVRAISON" -> {
                        ecart = v.subtract(min);
                        note = v.signum() == 0 ? CENT : min.multiply(CENT).divide(v, 2, RoundingMode.HALF_UP);
                    }
                    default -> { // PAIEMENT : le délai le plus long est la référence
                        ecart = max.subtract(v);
                        note = max.signum() == 0 ? CENT : v.multiply(CENT).divide(max, 2, RoundingMode.HALF_UP);
                    }
                }
                e.setEcartDefavorable(ecart);
                e.setSeuilApplique(seuil == null ? null : seuil.getValeurSeuil());
                // Égalité au seuil acceptée : seul un écart strictement supérieur est un dépassement.
                BigDecimal compare = "PRIX".equals(k.getCode()) && seuil != null && seuil.getUnite().est("POURCENT")
                        ? e.getEcartPourcentage() : ecart;
                boolean depasse = seuil != null && compare != null && compare.compareTo(seuil.getValeurSeuil()) > 0;
                e.setDepasseSeuil(depasse);
                e.setNote(note);
                e.setPoidsApplique(k.getPoids());
                BigDecimal pondere = note.multiply(k.getPoids()).divide(sommePoids, 3, RoundingMode.HALF_UP);
                e.setScorePondere(pondere);
                a.getEvaluations().add(e);
                scores.merge(d.getId(), pondere, BigDecimal::add);
                if (depasse) depassements.merge(d.getId(), 1, Integer::sum);
            }
        }
        for (DevisFournisseur d : offres) {
            ResultatComparaison r = new ResultatComparaison();
            r.setAnalyse(a);
            r.setDevis(d);
            r.setMontantTotal(d.getMontantTotal());
            r.setScoreFinal(scores.getOrDefault(d.getId(), BigDecimal.ZERO).min(CENT).setScale(3, RoundingMode.HALF_UP));
            int n = depassements.getOrDefault(d.getId(), 0);
            r.setNombreSeuilsDepasse(n);
            r.setStatutSeuils(refs.ref(StatutSeuils.class, n > 0 ? "DEPASSEMENT" : "DANS_LES_SEUILS"));
            a.getResultats().add(r);
        }
        a.getResultats().sort(Comparator.comparing(ResultatComparaison::getScoreFinal).reversed());
        a = analyses.save(a);
        ResultatComparaison reco = a.getRecommande();
        journal.historiser(ENTITE, consultationId, "ANALYSE_TRANSMISE_DG", createurId, offres.size() + " offre(s) comparée(s), recommandation : "
                + reco.getDevis().getFournisseur().getEmail() + " (score " + reco.getScoreFinal().stripTrailingZeros().toPlainString() + ")");
        journal.notifierRole("Direction générale", "Décision fournisseur attendue : " + c.getNumero(),
                "Le comparatif des offres pour " + c.getDemande().getNumero() + " est prêt.", "/achat/consultations/" + consultationId + "/comparatif");
        return a;
    }

    private static Set<Long> lignesDevis(DevisFournisseur d) {
        Set<Long> s = new HashSet<>();
        d.getLignes().forEach(l -> s.add(l.getDaLigne().getId()));
        return s;
    }

    private static BigDecimal valeur(String critere, DevisFournisseur d) {
        return switch (critere) {
            case "PRIX" -> d.getMontantTotal();
            case "LIVRAISON" -> BigDecimal.valueOf(d.getDelaiLivraisonJours() == null ? 0 : d.getDelaiLivraisonJours());
            default -> BigDecimal.valueOf(d.getDelaiPaiementJours() == null ? 0 : d.getDelaiPaiementJours());
        };
    }

    // ------------------------------------------------------------------ étape 6 : décision DG

    @Transactional
    public void decider(Long consultationId, String decision, Long devisId, String motif, Integer dgId) {
        Consultation c = consultation(consultationId);
        if (!c.estStatut("EN_COURS")) throw new IllegalStateException("La consultation est déjà clôturée.");
        AnalyseComparative a = analyseValidee(consultationId)
                .orElseThrow(() -> new IllegalStateException("Le comparatif n'a pas encore été transmis par le Directeur Achat."));
        String m = motif == null || motif.isBlank() ? null : motif.trim();
        String lienConsultation = "/achat/consultations/" + consultationId;
        switch (decision) {
            case "FOURNISSEUR_RETENU" -> {
                ResultatComparaison retenu = a.getResultats().stream().filter(r -> r.getDevis().getId().equals(devisId)).findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Choisissez un devis de ce comparatif."));
                ResultatComparaison reco = a.getRecommande();
                boolean autreQueReco = !retenu.getId().equals(reco.getId());
                if ((autreQueReco || retenu.getNombreSeuilsDepasse() > 0) && m == null)
                    throw new IllegalArgumentException(autreQueReco ? "Motif obligatoire : le devis retenu n'est pas celui recommandé (meilleur score)."
                            : "Motif obligatoire : le devis retenu dépasse au moins un seuil de tolérance.");
                for (ConsultationFournisseur cf : c.getFournisseurs()) {
                    if (cf.getDevis() == null) continue;
                    boolean gagnant = cf.getDevis().getId().equals(devisId);
                    cf.setStatut(refs.ref(StatutConsultationFournisseur.class, gagnant ? "SELECTIONNE" : "NON_RETENU"));
                    journal.notifierFournisseur(cf.getFournisseur().getId(), "Consultation " + c.getNumero() + " : résultat",
                            gagnant ? "Votre offre a été retenue. Le bon de commande officiel vous sera adressé (cette notification n'est pas une commande)."
                                    : "Votre offre n'a pas été retenue. Merci pour votre participation.", "/achat/fournisseur/consultations");
                }
                c.setStatut(refs.ref(StatutConsultation.class, "TERMINEE"));
                c.setDateCloture(LocalDateTime.now());
                consultations.save(c);
                journal.historiser(ENTITE, consultationId, "DECISION_FOURNISSEUR_RETENU", dgId, "Devis #" + devisId + " de "
                        + retenu.getDevis().getFournisseur().getEmail() + " retenu (score " + retenu.getScoreFinal().stripTrailingZeros().toPlainString()
                        + (autreQueReco ? ", différent de la recommandation" : ", recommandé") + ")" + (m == null ? "" : ". Motif : " + m));
                journal.notifierDirecteurAchat("Fournisseur retenu pour " + c.getNumero(), "Préparez et envoyez le bon de commande.", "/achat/commandes/a-creer");
            }
            case "RECONSULTATION", "REJET" -> {
                if (m == null) throw new IllegalArgumentException("Le motif est obligatoire.");
                c.setStatut(refs.ref(StatutConsultation.class, "ANNULEE"));
                c.setDateCloture(LocalDateTime.now());
                consultations.save(c);
                journal.historiser(ENTITE, consultationId, "DECISION_" + decision, dgId, m);
                journal.notifierDirecteurAchat(("REJET".equals(decision) ? "Achat rejeté par la DG : " : "Nouvelle consultation demandée : ") + c.getNumero(), m,
                        "REJET".equals(decision) ? "/achat/demandes/" + c.getDemande().getId() : "/achat/consultations");
            }
            case "PRECISIONS" -> {
                if (m == null) throw new IllegalArgumentException("Précisez les informations attendues.");
                journal.historiser(ENTITE, consultationId, "DEMANDE_PRECISIONS", dgId, m);
                journal.notifierDirecteurAchat("Précisions demandées par la DG : " + c.getNumero(), m, lienConsultation + "/comparatif");
            }
            default -> throw new IllegalArgumentException("Décision inconnue.");
        }
    }

    // ------------------------------------------------------------------ outils

    private Responsable fournisseur(Integer id) {
        Responsable r = responsable(id);
        if (r.getRole() == null || !ROLE_FOURNISSEUR.equals(r.getRole().getLibelle()))
            throw new IllegalArgumentException(r.getEmail() + " n'a pas le rôle Fournisseur.");
        return r;
    }

    private Responsable responsable(Integer id) {
        return responsables.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }
}
