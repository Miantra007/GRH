package mg.grh.service.achat;

import mg.grh.exception.ResourceNotFoundException;
import mg.grh.dto.achat.ParametresApprobationForm;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Règles du module 3 : budget, choix DG et approbations configurables. */
@Service
public class ValidationAchatService {
    private final DemandeAchatRepository daRepo;
    private final ProformaRepository proformaRepo;
    private final StatutDaRepository statutRepo;
    private final ResponsableRepository responsableRepo;
    private final ConfirmationBudgetRepository budgetRepo;
    private final ApprobationDaRepository approbationRepo;
    private final NiveauApprobationRepository niveauRepo;
    private final ParametreApprobationRepository parametreRepo;

    public ValidationAchatService(DemandeAchatRepository daRepo, ProformaRepository proformaRepo,
            StatutDaRepository statutRepo, ResponsableRepository responsableRepo,
            ConfirmationBudgetRepository budgetRepo, ApprobationDaRepository approbationRepo,
            NiveauApprobationRepository niveauRepo, ParametreApprobationRepository parametreRepo) {
        this.daRepo=daRepo; this.proformaRepo=proformaRepo; this.statutRepo=statutRepo;
        this.responsableRepo=responsableRepo; this.budgetRepo=budgetRepo; this.approbationRepo=approbationRepo;
        this.niveauRepo=niveauRepo; this.parametreRepo=parametreRepo;
    }

    @Transactional(readOnly=true)
    public List<DemandeAchat> demandes() {
        return daRepo.findByStatutDaLibelleOrderByDateSoumissionAsc("SOUMIS").stream()
                .filter(da -> proformaRepo.findByDemandeAchatIdOrderByIdAsc(da.getId()).size() >= 3)
                .toList();
    }

    @Transactional(readOnly=true)
    public DemandeAchat demande(Integer id) { return daRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Demande d'achat introuvable.")); }
    @Transactional(readOnly=true)
    public List<Proforma> offres(Integer daId) { return proformaRepo.findByDemandeAchatIdOrderByIdAsc(daId); }
    @Transactional(readOnly=true)
    public Optional<ConfirmationBudget> budget(Integer daId) { return budgetRepo.findTopByDemandeAchatIdOrderByDateConfirmationDescIdDesc(daId); }
    @Transactional(readOnly=true)
    public List<ApprobationDa> historique(Integer daId) { return approbationRepo.findByDemandeAchatIdOrderByNiveauNiveauAsc(daId); }
    @Transactional(readOnly=true)
    public List<NiveauApprobation> niveaux() { return niveauRepo.findAllByOrderByNiveauAsc(); }
    @Transactional(readOnly=true)
    public boolean cumulatif() { return parametreRepo.findTopByOrderByDateEffetDescIdDesc().map(ParametreApprobation::getCumulatif).orElse(true); }

    @Transactional
    public void confirmerBudget(Integer daId, Integer financeId, BigDecimal montant, boolean disponible, String commentaire) {
        DemandeAchat da=demande(daId); verifierSoumis(da);
        if (proformaRepo.findByDemandeAchatIdOrderByIdAsc(daId).size()<3) throw new IllegalStateException("La consultation doit contenir au moins trois offres.");
        if (montant==null || montant.signum()<0) throw new IllegalArgumentException("Le montant budgétaire doit être positif ou nul.");
        if (commentaire!=null && commentaire.length()>255) throw new IllegalArgumentException("Le commentaire ne peut pas dépasser 255 caractères.");
        ConfirmationBudget c=new ConfirmationBudget(); c.setDemandeAchat(da); c.setResponsable(responsable(financeId));
        c.setMontant(montant); c.setDisponible(disponible); c.setCommentaire(commentaire==null?null:commentaire.trim()); c.setDateConfirmation(LocalDateTime.now());
        budgetRepo.save(c);
    }

    @Transactional
    public void choisirOffre(Integer daId, Integer dgId, Integer proformaId, String motif) {
        DemandeAchat da=demande(daId); verifierSoumis(da);
        ConfirmationBudget budget=budgetRepo.findTopByDemandeAchatIdOrderByDateConfirmationDescIdDesc(daId)
                .orElseThrow(() -> new IllegalStateException("La finance doit confirmer le budget avant le choix du fournisseur."));
        if (!Boolean.TRUE.equals(budget.getDisponible())) throw new IllegalStateException("Le budget n'est pas disponible pour cette demande.");
        Proforma offre=proformaRepo.findById(proformaId).orElseThrow(() -> new ResourceNotFoundException("Pro-forma introuvable."));
        if (!daId.equals(offre.getDemandeAchat().getId())) throw new SecurityException("Cette offre ne correspond pas à la demande.");
        if (da.getCreateur().getId().equals(dgId)) throw new SecurityException("Le créateur ne peut pas choisir le fournisseur de sa propre demande.");
        BigDecimal total=total(offre);
        if (total.compareTo(budget.getMontant())>0) throw new IllegalStateException("Le total de l'offre dépasse le montant budgétaire confirmé.");
        if (motif!=null && motif.length()>255) throw new IllegalArgumentException("Le motif ne peut pas dépasser 255 caractères.");
        da.setProformaRetenu(offre); da.setDecideurChoix(responsable(dgId)); da.setDateChoix(LocalDateTime.now()); da.setMotifChoix(motif==null?null:motif.trim());
        daRepo.save(da);
    }

    @Transactional
    public void decider(Integer daId, Integer approbateurId, boolean approuver, String motif) {
        DemandeAchat da=demande(daId); verifierSoumis(da);
        Proforma choisie=da.getProformaRetenu();
        if (choisie==null || da.getDecideurChoix()==null) throw new IllegalStateException("La direction générale doit d'abord choisir le fournisseur.");
        if (da.getCreateur().getId().equals(approbateurId)) throw new SecurityException("Le créateur ne peut pas approuver sa propre demande.");
        if (!approuver && (motif==null || motif.isBlank())) throw new IllegalArgumentException("Un motif est obligatoire pour rejeter la demande.");
        if (motif!=null && motif.length()>255) throw new IllegalArgumentException("Le motif ne peut pas dépasser 255 caractères.");
        List<NiveauApprobation> requis=niveauxRequis(total(choisie));
        if (requis.isEmpty()) throw new IllegalStateException("Aucun niveau d'approbation n'est configuré.");
        List<ApprobationDa> historique=approbationRepo.findByDemandeAchatIdOrderByNiveauNiveauAsc(daId);
        if (historique.stream().anyMatch(a -> !a.estApprouvee())) throw new IllegalStateException("La demande a déjà été rejetée.");
        Set<Integer> approuves=new HashSet<>(); historique.forEach(a -> approuves.add(a.getNiveau().getNiveau()));
        NiveauApprobation prochain=requis.stream().filter(n -> !approuves.contains(n.getNiveau())).findFirst()
                .orElseThrow(() -> new IllegalStateException("Tous les niveaux requis ont déjà approuvé la demande."));
        Responsable acteur=responsable(approbateurId);
        if (prochain.getRole()==null || acteur.getRole()==null || !prochain.getRole().getId().equals(acteur.getRole().getId()))
            throw new SecurityException("Votre rôle ne correspond pas au niveau d'approbation requis : " + prochain.getLibelle() + ".");
        ApprobationDa a=new ApprobationDa(); a.setDemandeAchat(da); a.setCreateur(da.getCreateur()); a.setNiveau(prochain);
        a.setApprobateur(acteur); a.setDecision(approuver?1:2); a.setMotif(motif==null?null:motif.trim()); a.setDateDecision(LocalDateTime.now());
        approbationRepo.save(a);
        if (!approuver) da.setStatutDa(statut("REJETE"));
        else if (historique.size()+1==requis.size()) da.setStatutDa(statut("APPROUVE"));
        daRepo.save(da);
    }

    @Transactional
    public void enregistrerParametres(Integer responsableId, ParametresApprobationForm form) {
        responsable(responsableId);
        if (form==null || form.getNiveaux()==null || form.getNiveaux().isEmpty()) throw new IllegalArgumentException("Au moins un niveau d'approbation est requis.");
        boolean plafondOuvert=false; BigDecimal plafondPrecedent=BigDecimal.ZERO;
        List<ParametresApprobationForm.Niveau> entrees=form.getNiveaux().stream().sorted(Comparator.comparing(ParametresApprobationForm.Niveau::getNiveau)).toList();
        for (int i=0;i<entrees.size();i++) {
            ParametresApprobationForm.Niveau entree=entrees.get(i);
            NiveauApprobation niveau=niveauRepo.findById(entree.getNiveau()).orElseThrow(() -> new ResourceNotFoundException("Niveau d'approbation introuvable."));
            if (entree.getMontantMax()==null) {
                if(i!=entrees.size()-1) throw new IllegalArgumentException("Seul le dernier niveau peut être sans plafond.");
                plafondOuvert=true;
            } else {
                if (entree.getMontantMax().signum()<=0 || entree.getMontantMax().compareTo(plafondPrecedent)<=0) throw new IllegalArgumentException("Les plafonds doivent être strictement positifs et croissants.");
                plafondPrecedent=entree.getMontantMax();
            }
            niveau.setMontantMax(entree.getMontantMax()); niveauRepo.save(niveau);
        }
        if (!plafondOuvert) throw new IllegalArgumentException("Le dernier niveau doit rester sans plafond.");
        ParametreApprobation p=new ParametreApprobation(); p.setCumulatif(Boolean.TRUE.equals(form.getCumulatif())); p.setDateEffet(LocalDate.now()); parametreRepo.save(p);
    }

    private List<NiveauApprobation> niveauxRequis(BigDecimal montant) {
        List<NiveauApprobation> niveaux=niveauRepo.findAllByOrderByNiveauAsc();
        if (niveaux.isEmpty()) return List.of();
        NiveauApprobation cible=niveaux.stream().filter(n -> n.getMontantMax()==null || montant.compareTo(n.getMontantMax())<=0).findFirst().orElse(niveaux.get(niveaux.size()-1));
        boolean cumulatif=parametreRepo.findTopByOrderByDateEffetDescIdDesc().map(ParametreApprobation::getCumulatif).orElse(true);
        return cumulatif?niveaux.stream().filter(n -> n.getNiveau()<=cible.getNiveau()).toList():List.of(cible);
    }
    private BigDecimal total(Proforma p) { return p.getLignes().stream().map(l -> l.getQuantite().multiply(l.getPrixUnitaire())).reduce(BigDecimal.ZERO,BigDecimal::add); }
    private void verifierSoumis(DemandeAchat da) { if (da.getStatutDa()==null || !"SOUMIS".equals(da.getStatutDa().getLibelle())) throw new IllegalStateException("La DA doit être au statut SOUMIS."); }
    private Responsable responsable(Integer id) { return responsableRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable.")); }
    private StatutDa statut(String libelle) { return statutRepo.findByLibelle(libelle).orElseThrow(() -> new IllegalStateException("Le statut " + libelle + " doit être initialisé.")); }
}
