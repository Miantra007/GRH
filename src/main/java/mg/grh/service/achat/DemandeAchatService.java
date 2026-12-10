package mg.grh.service.achat;

import mg.grh.dto.achat.DemandeAchatForm;
import mg.grh.exception.ResourceNotFoundException;
import mg.grh.model.Departement;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.repository.DepartementRepository;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Workflow du module 1 : brouillon, validation hiérarchique HMP, puis soumission. */
@Service
public class DemandeAchatService {
    private final DemandeAchatRepository demandeRepo;
    private final TypeDemandeRepository typeRepo;
    private final StatutDaRepository statutRepo;
    private final DepartementRepository departementRepo;
    private final CentreCoutRepository centreCoutRepo;
    private final ResponsableRepository responsableRepo;
    private final ArticleRepository articleRepo;
    private final PrioriteChoixRepository prioriteRepo;

    public DemandeAchatService(DemandeAchatRepository demandeRepo, TypeDemandeRepository typeRepo,
            StatutDaRepository statutRepo, DepartementRepository departementRepo, CentreCoutRepository centreCoutRepo,
            ResponsableRepository responsableRepo, ArticleRepository articleRepo, PrioriteChoixRepository prioriteRepo) {
        this.demandeRepo = demandeRepo; this.typeRepo = typeRepo; this.statutRepo = statutRepo;
        this.departementRepo = departementRepo; this.centreCoutRepo = centreCoutRepo;
        this.responsableRepo = responsableRepo; this.articleRepo = articleRepo;
        this.prioriteRepo = prioriteRepo;
    }

    @Transactional(readOnly = true)
    public List<DemandeAchat> mesDemandes(Integer responsableId) {
        return demandeRepo.findByCreateurIdOrderByDateCreationDesc(responsableId);
    }

    @Transactional(readOnly = true)
    public List<DemandeAchat> hmpAValider(Integer responsableId) {
        return demandeRepo.findByDepartementResponsableIdAndTypeDemandeLibelleAndStatutDaLibelleOrderByDateCreationAsc(
                responsableId, "HMP", "BROUILLON").stream()
                .filter(da -> da.getValideurHierarchique() == null).toList();
    }

    @Transactional(readOnly = true)
    public DemandeAchat trouverAccessible(Integer daId, Integer responsableId) {
        DemandeAchat da = trouver(daId);
        boolean createur = da.getCreateur().getId().equals(responsableId);
        boolean chef = da.getDepartement().getResponsable() != null
                && da.getDepartement().getResponsable().getId().equals(responsableId);
        if (!createur && !chef) throw new SecurityException("Vous n'avez pas accès à cette demande d'achat.");
        return da;
    }

    @Transactional
    public DemandeAchat creer(Integer createurId, DemandeAchatForm formulaire) {
        DemandeAchat da = new DemandeAchat();
        // Le numéro définitif dépend de l'identifiant généré par PostgreSQL.
        // Une valeur technique temporaire satisfait l'unicité/non-nullité au premier INSERT.
        // numero est en VARCHAR(30) : un UUID complet (40 caractères avec le préfixe) ne tiendrait pas
        da.setNumero("TMP-" + UUID.randomUUID().toString().substring(0, 20));
        da.setCreateur(responsable(createurId));
        da.setStatutDa(statut("BROUILLON"));
        da.setPrioriteChoix(prioriteRepo.findByLibelle("DELAI")
                .orElseThrow(() -> new IllegalStateException("La priorité DELAI doit être initialisée.")));
        da.setDateCreation(LocalDateTime.now());
        appliquerFormulaire(da, formulaire);
        da = demandeRepo.saveAndFlush(da);
        da.setNumero("DA-" + Year.now().getValue() + "-" + String.format("%05d", da.getId()));
        return demandeRepo.save(da);
    }

    @Transactional
    public DemandeAchat modifier(Integer daId, Integer createurId, DemandeAchatForm formulaire) {
        DemandeAchat da = trouver(daId);
        verifierCreateurEtBrouillon(da, createurId);
        if (da.getValideurHierarchique() != null) {
            throw new IllegalStateException("La DA a déjà été validée par le chef hiérarchique et ne peut plus être modifiée.");
        }
        appliquerFormulaire(da, formulaire);
        return demandeRepo.save(da);
    }

    @Transactional
    public void validerHmp(Integer daId, Integer chefId) {
        DemandeAchat da = trouver(daId);
        if (!da.estHmp() || !da.estBrouillon()) throw new IllegalStateException("Seule une DA HMP en brouillon peut être validée hiérarchiquement.");
        Responsable chef = responsable(chefId);
        if (da.getCreateur().getId().equals(chefId)) throw new SecurityException("Le créateur ne peut pas valider sa propre DA.");
        if (da.getDepartement().getResponsable() == null || !chefId.equals(da.getDepartement().getResponsable().getId())) {
            throw new SecurityException("Vous n'êtes pas le chef du département demandeur.");
        }
        if (da.getValideurHierarchique() != null) throw new IllegalStateException("Cette DA a déjà été validée hiérarchiquement.");
        da.setValideurHierarchique(chef);
        da.setDateValidationHierarchique(LocalDateTime.now());
        demandeRepo.save(da);
    }

    @Transactional
    public void soumettre(Integer daId, Integer createurId) {
        DemandeAchat da = trouver(daId);
        verifierCreateurEtBrouillon(da, createurId);
        verifierComplete(da);
        if (da.estHmp() && (da.getValideurHierarchique() == null || da.getDateValidationHierarchique() == null)) {
            throw new IllegalStateException("La DA HMP doit être validée par le chef hiérarchique avant sa soumission.");
        }
        da.setStatutDa(statut("SOUMIS"));
        da.setDateSoumission(LocalDateTime.now());
        demandeRepo.save(da);
    }

    private void appliquerFormulaire(DemandeAchat da, DemandeAchatForm f) {
        if (f == null) throw new IllegalArgumentException("Le formulaire est obligatoire.");
        TypeDemande type = typeRepo.findById(f.getTypeDemandeId()).orElseThrow(() -> new ResourceNotFoundException("Type de demande introuvable."));
        Departement dept = departementRepo.findById(f.getDepartementId()).orElseThrow(() -> new ResourceNotFoundException("Département introuvable."));
        CentreCout centre = centreCoutRepo.findById(f.getCentreCoutId()).orElseThrow(() -> new ResourceNotFoundException("Centre de coût introuvable."));
        if (centre.getDepartement() != null && !centre.getDepartement().getId().equals(dept.getId())) {
            throw new IllegalArgumentException("Le centre de coût choisi n'appartient pas au département demandeur.");
        }
        if (f.getJustification() == null || f.getJustification().isBlank()) throw new IllegalArgumentException("La justification est obligatoire.");
        if (f.getDateSouhaitee() == null) throw new IllegalArgumentException("La date souhaitée est obligatoire.");
        if (f.getLignes() == null || f.getLignes().isEmpty()) throw new IllegalArgumentException("Ajoutez au moins un article à la demande.");

        da.setTypeDemande(type); da.setDepartement(dept); da.setCentreCout(centre);
        da.setJustification(f.getJustification().trim()); da.setDateSouhaitee(f.getDateSouhaitee());
        da.getLignes().clear();
        Set<Integer> articles = new HashSet<>();
        for (DemandeAchatForm.Ligne ligneForm : f.getLignes()) {
            if (ligneForm == null || ligneForm.getArticleId() == null || ligneForm.getQuantite() == null
                    || ligneForm.getQuantite().compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Chaque ligne doit contenir un article et une quantité strictement positive.");
            }
            Article article = articleRepo.findById(ligneForm.getArticleId()).orElseThrow(() -> new ResourceNotFoundException("Article introuvable."));
            if (!Boolean.TRUE.equals(article.getActif())) throw new IllegalArgumentException("L'article « " + article.getDesignation() + " » est inactif.");
            if (!type.getId().equals(article.getTypeDemande().getId())) throw new IllegalArgumentException("L'article « " + article.getDesignation() + " » ne correspond pas au type " + type.getLibelle() + ".");
            if (!articles.add(article.getId())) throw new IllegalArgumentException("L'article « " + article.getDesignation() + " est présent plusieurs fois.");
            DaLigne ligne = new DaLigne();
            ligne.setDemandeAchat(da); ligne.setArticle(article); ligne.setTypeDemande(type);
            ligne.setQuantite(ligneForm.getQuantite()); ligne.setCommentaire(ligneForm.getCommentaire());
            da.getLignes().add(ligne);
        }
    }

    private void verifierComplete(DemandeAchat da) {
        if (da.getLignes().isEmpty() || da.getDateSouhaitee() == null || da.getJustification() == null || da.getJustification().isBlank()) {
            throw new IllegalStateException("La DA doit contenir une justification, une date souhaitée et au moins une ligne.");
        }
    }
    private void verifierCreateurEtBrouillon(DemandeAchat da, Integer createurId) {
        if (!da.getCreateur().getId().equals(createurId)) throw new SecurityException("Seul le créateur peut effectuer cette action.");
        if (!da.estBrouillon()) throw new IllegalStateException("Cette action n'est possible que sur une DA en brouillon.");
    }
    private DemandeAchat trouver(Integer id) { return demandeRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Demande d'achat introuvable.")); }
    private Responsable responsable(Integer id) { return responsableRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable.")); }
    private StatutDa statut(String libelle) { return statutRepo.findByLibelle(libelle).orElseThrow(() -> new IllegalStateException("Le statut " + libelle + " doit être initialisé.")); }
}
