package mg.grh.service.achat;

import mg.grh.dto.achat.DemandeAchatForm;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Departement;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.model.achat.ref.DecisionValidationDa;
import mg.grh.model.achat.ref.PrioriteDa;
import mg.grh.model.achat.ref.StatutDa;
import mg.grh.repository.DepartementRepository;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * Étapes 1 et 2 : création de la DA par le responsable (Manager) du département,
 * puis validation par le directeur de CE département (table departement).
 *
 * Règles : le créateur ne valide jamais sa propre demande ; une DA soumise n'est plus
 * modifiable (sauf retour « A_CORRIGER » tracé) ; une seule décision finale par DA.
 * Cas du département Achat (responsable = directeur) : la validation est déléguée à la DG.
 */
@Service
public class DemandeAchatService {

    public static final String ENTITE = "DEMANDE_ACHAT";
    private static final List<String> DECISIONS_FINALES = List.of("APPROUVEE", "REJETEE");

    private final DemandeAchatRepository demandes;
    private final ValidationDaRepository validations;
    private final ArticleRepository articles;
    private final CentreCoutRepository centres;
    private final BudgetRepository budgets;
    private final DepartementRepository departements;
    private final ResponsableRepository responsables;
    private final ReferenceAchatService refs;
    private final JournalAchatService journal;

    public DemandeAchatService(DemandeAchatRepository demandes, ValidationDaRepository validations, ArticleRepository articles,
            CentreCoutRepository centres, BudgetRepository budgets, DepartementRepository departements,
            ResponsableRepository responsables, ReferenceAchatService refs, JournalAchatService journal) {
        this.demandes = demandes; this.validations = validations; this.articles = articles; this.centres = centres;
        this.budgets = budgets; this.departements = departements; this.responsables = responsables;
        this.refs = refs; this.journal = journal;
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public DemandeAchat demande(Long id) {
        return demandes.findById(id).orElseThrow(() -> new ResourceNotFoundException("Demande d'achat introuvable."));
    }

    /** Départements dont l'utilisateur est le responsable : il peut y créer des DA. */
    @Transactional(readOnly = true)
    public List<Departement> departementsGeres(Integer userId) { return departements.findByResponsableId(userId); }

    @Transactional(readOnly = true)
    public List<Departement> departementsDiriges(Integer userId) { return departements.findByDirecteurId(userId); }

    @Transactional(readOnly = true)
    public List<DemandeAchat> mesDemandes(Integer userId) { return demandes.findByCreateurIdOrderByDateCreationDesc(userId); }

    /** DA des départements dirigés par l'utilisateur (suivi du directeur). */
    @Transactional(readOnly = true)
    public List<DemandeAchat> demandesDirigees(Integer userId) {
        List<Integer> ids = departementsDiriges(userId).stream().map(Departement::getId).toList();
        return ids.isEmpty() ? List.of() : demandes.findByDepartementIdInOrderByDateCreationDesc(ids);
    }

    /** Toutes les DA sorties du brouillon (Directeur Achat, DG, Finance, Magasinier). */
    @Transactional(readOnly = true)
    public List<DemandeAchat> demandesTransmises() {
        return demandes.findAllByOrderByDateCreationDesc().stream()
                .filter(d -> !d.estStatut("BROUILLON")).toList();
    }

    /** DA soumises que cet utilisateur doit valider. */
    @Transactional(readOnly = true)
    public List<DemandeAchat> aValider(Integer userId, boolean estDg) {
        return demandes.findByStatutCodeOrderByDateSoumissionAsc("SOUMISE").stream()
                .filter(d -> peutValider(d, userId, estDg)).toList();
    }

    @Transactional(readOnly = true)
    public List<ValidationDa> validations(Long daId) { return validations.findByDemandeIdOrderByDateDecisionAsc(daId); }

    /** Vrai quand le créateur est lui-même le directeur du département (cas du département Achat). */
    public boolean validationDelegueeDg(DemandeAchat da) {
        Responsable dir = da.getDepartement().getDirecteur();
        return dir != null && dir.getId().equals(da.getCreateur().getId());
    }

    public boolean peutValider(DemandeAchat da, Integer userId, boolean estDg) {
        if (!da.estStatut("SOUMISE") || da.getCreateur().getId().equals(userId)) return false;
        if (validationDelegueeDg(da)) return estDg;
        return da.getDepartement().estDirige(userId);
    }

    public String validateurAttendu(DemandeAchat da) {
        if (validationDelegueeDg(da)) return "Direction générale (délégation : le créateur est le directeur du département)";
        Responsable dir = da.getDepartement().getDirecteur();
        return dir == null ? "— (département sans directeur)" : dir.getEmail();
    }

    /** Budget annuel du centre de coût et montant déjà engagé par des BC (contrôle budgétaire indicatif). */
    @Transactional(readOnly = true)
    public Map<String, BigDecimal> budget(DemandeAchat da) {
        if (da.getCentreCout() == null) return null;
        int annee = LocalDate.now().getYear();
        Map<String, BigDecimal> r = new LinkedHashMap<>();
        BigDecimal alloue = budgets.findByCentreCoutIdAndAnnee(da.getCentreCout().getId(), annee)
                .map(Budget::getMontantAlloue).orElse(BigDecimal.ZERO);
        BigDecimal engage = demandes.montantEngage(da.getCentreCout().getId(), annee);
        r.put("alloue", alloue);
        r.put("engage", engage);
        r.put("reste", alloue.subtract(engage));
        return r;
    }

    // ------------------------------------------------------------------ étape 1 : création

    @Transactional
    public DemandeAchat creer(Integer userId, DemandeAchatForm form, boolean soumettre) {
        DemandeAchat da = new DemandeAchat();
        da.setNumero(NumeroAchat.temporaire());
        da.setCreateur(responsable(userId));
        da.setStatut(refs.ref(StatutDa.class, "BROUILLON"));
        appliquer(da, form, userId);
        da = demandes.saveAndFlush(da);
        da.setNumero(NumeroAchat.numero("DA", da.getId()));
        demandes.save(da);
        journal.historiser(ENTITE, da.getId(), "CREATION", userId, "DA créée en brouillon");
        if (soumettre) soumettre(da.getId(), userId);
        return da;
    }

    @Transactional
    public DemandeAchat modifier(Long id, Integer userId, DemandeAchatForm form, boolean soumettre) {
        DemandeAchat da = demande(id);
        verifierCreateur(da, userId);
        if (!da.estModifiable()) throw new IllegalStateException("Une DA soumise ne peut plus être modifiée.");
        appliquer(da, form, userId);
        da.setDateModification(LocalDateTime.now());
        demandes.save(da);
        journal.historiser(ENTITE, id, "MODIFICATION", userId, da.estStatut("A_CORRIGER") ? "Correction demandée prise en compte" : "Brouillon modifié");
        if (soumettre) soumettre(id, userId);
        return da;
    }

    @Transactional
    public void soumettre(Long id, Integer userId) {
        DemandeAchat da = demande(id);
        verifierCreateur(da, userId);
        if (!da.estModifiable()) throw new IllegalStateException("Seule une DA en brouillon ou à corriger peut être soumise.");
        if (da.getLignes().isEmpty()) throw new IllegalStateException("Ajoutez au moins une ligne avant de soumettre.");
        if (da.getDepartement().getDirecteur() == null)
            throw new IllegalStateException("Le département « " + da.getDepartement().getNomDept() + " » n'a pas de directeur validateur.");
        boolean resoumission = da.estStatut("A_CORRIGER");
        da.setStatut(refs.ref(StatutDa.class, "SOUMISE"));
        da.setDateSoumission(LocalDateTime.now());
        demandes.save(da);
        journal.historiser(ENTITE, id, resoumission ? "RESOUMISSION" : "SOUMISSION", userId, "Envoyée au validateur : " + validateurAttendu(da));
        String titre = "DA " + da.getNumero() + " à valider";
        String msg = "Demande d'achat du département " + da.getDepartement().getNomDept() + " : " + da.getJustification();
        if (validationDelegueeDg(da)) journal.notifierRole("Direction générale", titre, msg, "/achat/demandes/" + id);
        else journal.notifierResponsable(da.getDepartement().getDirecteur().getId(), titre, msg, "/achat/demandes/" + id);
    }

    @Transactional
    public void annuler(Long id, Integer userId, String motif) {
        DemandeAchat da = demande(id);
        verifierCreateur(da, userId);
        if (!(da.estModifiable() || da.estStatut("SOUMISE"))) throw new IllegalStateException("Cette DA ne peut plus être annulée par le demandeur.");
        da.setStatut(refs.ref(StatutDa.class, "ANNULEE"));
        da.setDateModification(LocalDateTime.now());
        demandes.save(da);
        journal.historiser(ENTITE, id, "ANNULATION", userId, motif);
    }

    // ------------------------------------------------------------------ étape 2 : validation

    @Transactional
    public void decider(Long id, Integer userId, boolean estDg, String decision, String commentaire) {
        DemandeAchat da = demande(id);
        if (da.getCreateur().getId().equals(userId)) throw new SecurityException("Le créateur ne peut pas approuver sa propre demande.");
        if (!da.estStatut("SOUMISE")) throw new IllegalStateException("Seule une DA soumise peut être validée.");
        if (!peutValider(da, userId, estDg)) throw new SecurityException("Vous n'êtes pas le directeur du département demandeur.");
        if (!List.of("APPROUVEE", "REJETEE", "A_CORRIGER").contains(decision)) throw new IllegalArgumentException("Décision inconnue.");
        if (!"APPROUVEE".equals(decision) && (commentaire == null || commentaire.isBlank()))
            throw new IllegalArgumentException("Le motif / commentaire est obligatoire pour un rejet ou une demande de correction.");
        if (DECISIONS_FINALES.contains(decision) && validations.existsByDemandeIdAndDecisionCodeIn(id, DECISIONS_FINALES))
            throw new IllegalStateException("Une décision finale a déjà été enregistrée pour cette DA.");

        ValidationDa v = new ValidationDa();
        v.setDemande(da);
        v.setValidateur(responsable(userId));
        v.setDecision(refs.ref(DecisionValidationDa.class, decision));
        v.setCommentaire(commentaire == null || commentaire.isBlank() ? null : commentaire.trim());
        validations.save(v);

        da.setStatut(refs.ref(StatutDa.class, decision));
        da.setDateModification(LocalDateTime.now());
        demandes.save(da);
        journal.historiser(ENTITE, id, "VALIDATION_" + decision, userId, v.getCommentaire());

        String lien = "/achat/demandes/" + id;
        switch (decision) {
            case "APPROUVEE" -> {
                journal.notifierResponsable(da.getCreateur().getId(), "DA " + da.getNumero() + " approuvée",
                        "Votre demande a été approuvée et transmise au Directeur Achat.", lien);
                journal.notifierDirecteurAchat("Nouvelle DA approuvée : " + da.getNumero(),
                        "Contrôlez le stock puis lancez la consultation si nécessaire.", "/achat/stock/demandes/" + id);
            }
            case "REJETEE" -> journal.notifierResponsable(da.getCreateur().getId(), "DA " + da.getNumero() + " rejetée", v.getCommentaire(), lien);
            default -> journal.notifierResponsable(da.getCreateur().getId(), "DA " + da.getNumero() + " à corriger", v.getCommentaire(), lien);
        }
    }

    // ------------------------------------------------------------------ outils

    private void appliquer(DemandeAchat da, DemandeAchatForm f, Integer userId) {
        if (f == null) throw new IllegalArgumentException("Le formulaire est obligatoire.");
        Departement dept = departementsGeres(userId).stream()
                .filter(d -> d.getId().equals(f.getDepartementId())).findFirst()
                .orElseThrow(() -> new SecurityException("Vous ne pouvez créer une DA que pour un département dont vous êtes le responsable."));
        if (f.getJustification() == null || f.getJustification().isBlank()) throw new IllegalArgumentException("La justification du besoin est obligatoire.");
        if (f.getDateSouhaitee() != null && f.getDateSouhaitee().isBefore(LocalDate.now()))
            throw new IllegalArgumentException("La date souhaitée ne peut pas être dans le passé.");
        CentreCout centre = null;
        if (f.getCentreCoutId() != null) {
            centre = centres.findById(f.getCentreCoutId()).orElseThrow(() -> new IllegalArgumentException("Centre de coût introuvable."));
            if (centre.getDepartement() != null && !centre.getDepartement().getId().equals(dept.getId()))
                throw new IllegalArgumentException("Le centre de coût n'appartient pas au département demandeur.");
        }
        da.setDepartement(dept);
        da.setCentreCout(centre);
        da.setPriorite(refs.parId(PrioriteDa.class, f.getPrioriteId()));
        da.setJustification(f.getJustification().trim());
        da.setDateSouhaitee(f.getDateSouhaitee());

        List<DemandeAchatForm.Ligne> saisies = f.getLignes() == null ? List.of()
                : f.getLignes().stream().filter(l -> l != null && l.getArticleId() != null).toList();
        if (saisies.isEmpty()) throw new IllegalArgumentException("Ajoutez au moins un article à la demande.");
        // Mise à jour en place : UNIQUE (id_da, id_article) interdit de supprimer puis réinsérer le même article
        // dans la même transaction (Hibernate exécute les INSERT avant les DELETE).
        Map<Long, DaLigne> existantes = new HashMap<>();
        da.getLignes().forEach(l -> existantes.put(l.getArticle().getId(), l));
        Set<Long> vus = new HashSet<>();
        for (DemandeAchatForm.Ligne s : saisies) {
            if (s.getQuantite() == null || s.getQuantite().signum() <= 0)
                throw new IllegalArgumentException("Chaque ligne doit avoir une quantité strictement positive.");
            Article article = articles.findById(s.getArticleId()).orElseThrow(() -> new IllegalArgumentException("Article introuvable."));
            if (!Boolean.TRUE.equals(article.getActif())) throw new IllegalArgumentException("L'article « " + article.getDesignation() + " » est inactif.");
            if (!vus.add(article.getId())) throw new IllegalArgumentException("L'article « " + article.getDesignation() + " » est présent plusieurs fois.");
            DaLigne l = existantes.get(article.getId());
            if (l == null) {
                l = new DaLigne();
                l.setDemande(da);
                l.setArticle(article);
                da.getLignes().add(l);
            }
            l.setQuantiteDemandee(s.getQuantite());
            l.setSpecification(s.getSpecification() == null || s.getSpecification().isBlank() ? null : s.getSpecification().trim());
        }
        da.getLignes().removeIf(l -> !vus.contains(l.getArticle().getId()));
    }

    private void verifierCreateur(DemandeAchat da, Integer userId) {
        if (!da.getCreateur().getId().equals(userId)) throw new SecurityException("Seul le créateur de la DA peut effectuer cette action.");
    }

    private Responsable responsable(Integer id) {
        return responsables.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable."));
    }
}
