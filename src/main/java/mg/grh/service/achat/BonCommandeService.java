package mg.grh.service.achat;

import mg.grh.dto.achat.BcVersionForm;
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

/** Module 4 : génération, approbation et envoi des versions de BC. */
@Service
public class BonCommandeService {
    private final BonCommandeRepository bcRepo; private final BcVersionRepository versionRepo;
    private final ApprobationBcRepository approbationRepo; private final DemandeAchatRepository daRepo;
    private final ProformaRepository proformaRepo; private final ResponsableRepository responsableRepo;
    private final TauxTvaRepository tvaRepo; private final StatutBcRepository statutRepo;
    private final StatutBcVersionRepository statutVersionRepo; private final NiveauApprobationRepository niveauRepo;
    private final ParametreApprobationRepository parametreRepo; private final BcLigneRepository ligneRepo; private final StatutDaRepository statutDaRepo;

    public BonCommandeService(BonCommandeRepository bcRepo,BcVersionRepository versionRepo,ApprobationBcRepository approbationRepo,
            DemandeAchatRepository daRepo,ProformaRepository proformaRepo,ResponsableRepository responsableRepo,TauxTvaRepository tvaRepo,
            StatutBcRepository statutRepo,StatutBcVersionRepository statutVersionRepo,NiveauApprobationRepository niveauRepo,
            ParametreApprobationRepository parametreRepo,BcLigneRepository ligneRepo,StatutDaRepository statutDaRepo) {
        this.bcRepo=bcRepo; this.versionRepo=versionRepo; this.approbationRepo=approbationRepo; this.daRepo=daRepo; this.proformaRepo=proformaRepo;
        this.responsableRepo=responsableRepo; this.tvaRepo=tvaRepo; this.statutRepo=statutRepo; this.statutVersionRepo=statutVersionRepo;
        this.niveauRepo=niveauRepo; this.parametreRepo=parametreRepo;
        this.ligneRepo=ligneRepo;this.statutDaRepo=statutDaRepo;
    }

    @Transactional(readOnly=true) public List<BonCommande> commandes(){return bcRepo.findAllByOrderByDateBcDesc();}
    @Transactional(readOnly=true) public List<DemandeAchat> demandesApprouvees(){return daRepo.findByStatutDaLibelleOrderByDateSoumissionAsc("APPROUVE").stream().filter(da->!bcRepo.existsByDemandeAchatId(da.getId())).toList();}
    @Transactional(readOnly=true) public BonCommande commande(Integer id){return bcRepo.findById(id).orElseThrow(()->new ResourceNotFoundException("Bon de commande introuvable."));}
    @Transactional(readOnly=true) public BcVersion version(Integer id){return versionRepo.findById(id).orElseThrow(()->new ResourceNotFoundException("Version du bon de commande introuvable."));}
    @Transactional(readOnly=true) public BcVersion versionCourante(Integer bcId){BonCommande bc=commande(bcId);return versionRepo.findByBonCommandeIdOrderByNoVersionDesc(bcId).stream().filter(v->v.getNoVersion().equals(bc.getVersionCourante())).findFirst().orElseThrow(()->new ResourceNotFoundException("Version approuvée introuvable."));}
    @Transactional(readOnly=true) public List<ApprobationBc> historique(Integer versionId){return approbationRepo.findByVersionIdOrderByNiveauNiveauAsc(versionId);}

    /** Les BC envoyés à ce fournisseur, pour son espace. Un BC encore en préparation ou en
     *  approbation n'engage pas l'entreprise : le fournisseur ne le voit pas. */
    @Transactional(readOnly=true)
    public List<BonCommande> commandesDuFournisseur(Integer fournisseurId){
        return bcRepo.findByFournisseurIdOrderByDateBcDesc(fournisseurId).stream()
                .filter(bc->bc.getDateEnvoi()!=null)
                .toList();
    }

    /** Le BC demandé, à condition qu'il soit bien adressé à ce fournisseur et déjà envoyé. */
    @Transactional(readOnly=true)
    public BonCommande commandeDuFournisseur(Integer bcId,Integer fournisseurId){
        BonCommande bc=commande(bcId);
        if(!bc.getFournisseur().getId().equals(fournisseurId)) throw new SecurityException("Ce bon de commande ne vous est pas adressé.");
        if(bc.getDateEnvoi()==null) throw new SecurityException("Ce bon de commande ne vous a pas encore été envoyé.");
        return bc;
    }
    @Transactional(readOnly=true) public List<TauxTva> tauxTva(){return tvaRepo.findAll().stream().sorted(Comparator.comparing(TauxTva::getDateDebut).reversed()).toList();}

    @Transactional
    public BonCommande creer(Integer daId,Integer acheteurId,String conditions){
        DemandeAchat da=daRepo.findById(daId).orElseThrow(()->new ResourceNotFoundException("Demande d'achat introuvable."));
        if(!"APPROUVE".equals(da.getStatutDa().getLibelle())||da.getProformaRetenu()==null)throw new IllegalStateException("Seule une DA approuvée avec fournisseur retenu peut devenir un BC.");
        if(bcRepo.existsByDemandeAchatId(daId))throw new IllegalStateException("Un bon de commande existe déjà pour cette DA.");
        Proforma p=proformaRepo.findById(da.getProformaRetenu().getId()).orElseThrow(()->new ResourceNotFoundException("Pro-forma retenu introuvable."));
        if(p.getLignes().isEmpty())throw new IllegalStateException("Le pro-forma retenu ne contient aucune ligne.");
        if(conditions!=null&&conditions.length()>255)throw new IllegalArgumentException("Les conditions ne peuvent pas dépasser 255 caractères.");
        Responsable acheteur=responsable(acheteurId); BonCommande bc=new BonCommande(); bc.setNumero("TMP-"+UUID.randomUUID().toString().substring(0,20)); bc.setDemandeAchat(da);
        bc.setFournisseur(p.getFournisseur());bc.setProforma(p);bc.setAcheteur(acheteur);bc.setDateBc(LocalDate.now());
        bc.setDelaiLivraisonJours(p.getDelaiLivraisonJours());bc.setDelaiPaiementJours(p.getDelaiPaiementJours());bc.setConditions(conditions==null?null:conditions.trim());
        bc.setStatutBc(statut("EN_PREPARATION"));bc.setVersionCourante(0); bc=bcRepo.saveAndFlush(bc);
        bc.setNumero("BC-"+Year.now().getValue()+"-"+String.format("%05d",bc.getId()));
        List<TauxTva> taux=tvaRepo.findAll().stream().filter(t->!t.getDateDebut().isAfter(LocalDate.now())&&(t.getDateFin()==null||!t.getDateFin().isBefore(LocalDate.now())))
                .sorted(Comparator.comparing(TauxTva::getDateDebut).reversed()).toList();
        if(taux.isEmpty())throw new IllegalStateException("Aucun taux de TVA applicable n'est configuré.");
        TauxTva tva=taux.get(0); BcVersion v=new BcVersion();v.setBonCommande(bc);v.setNoVersion(1);v.setCreateur(acheteur);v.setDateCreation(LocalDateTime.now());v.setStatut(statutVersion("BROUILLON"));
        for(ProformaLigne pl:p.getLignes()){
            BcLigne ligne=new BcLigne();ligne.setBonCommande(bc);ligne.setDaLigne(pl.getDaLigne());ligne.setArticle(pl.getDaLigne().getArticle());ligne.setLigneClose(false);
            ligne=saveLigne(bc,ligne);
            ajouterLigneVersion(v,bc,ligne,pl.getQuantite(),pl.getPrixUnitaire(),tva);
        }
        versionRepo.save(v);bcRepo.save(bc);da.setStatutDa(daRepoStatus("COMMANDE"));daRepo.save(da);return bc;
    }

    @Transactional
    public BcVersion creerAvenant(Integer bcId,Integer createurId,BcVersionForm form){
        BonCommande bc=commande(bcId); if("ANNULE".equals(bc.getStatutBc().getLibelle()))throw new IllegalStateException("Un BC annulé ne peut pas recevoir d'avenant.");
        if(!bc.getAcheteur().getId().equals(createurId))throw new SecurityException("Seul l'acheteur responsable du BC peut créer un avenant.");
        if(bc.getVersionCourante()==null||bc.getVersionCourante()<1)throw new IllegalStateException("Le BC doit avoir une version approuvée avant un avenant.");
        BcVersion derniere=versionRepo.findTopByBonCommandeIdOrderByNoVersionDesc(bcId).orElseThrow(()->new IllegalStateException("Version courante introuvable."));
        if("BROUILLON".equals(derniere.getStatut().getLibelle())||"EN_APPROBATION".equals(derniere.getStatut().getLibelle()))throw new IllegalStateException("Une version est déjà en cours de validation.");
        BcVersion courante=derniere;
        if(!"APPROUVE".equals(courante.getStatut().getLibelle())){
            courante=versionRepo.findByBonCommandeIdOrderByNoVersionDesc(bcId).stream().filter(v->v.getNoVersion().equals(bc.getVersionCourante())).findFirst().orElseThrow();
        }
        if(!"APPROUVE".equals(courante.getStatut().getLibelle()))throw new IllegalStateException("La dernière version approuvée est introuvable.");
        if(form==null||form.getLignes()==null||form.getLignes().size()!=courante.getLignes().size())throw new IllegalArgumentException("Toutes les lignes de la version précédente doivent être reprises.");
        Map<Integer,BcVersionForm.Ligne> saisies=new HashMap<>();for(var l:form.getLignes())if(l!=null&&l.getBcLigneId()!=null)saisies.put(l.getBcLigneId(),l);
        if(form.getMotif()==null||form.getMotif().isBlank())throw new IllegalArgumentException("Le motif de l'avenant est obligatoire.");
        if(form.getMotif().length()>255||(form.getConditions()!=null&&form.getConditions().length()>255))throw new IllegalArgumentException("Le motif et les conditions sont limités à 255 caractères.");
        BcVersion v=new BcVersion();v.setBonCommande(bc);v.setNoVersion(versionRepo.findTopByBonCommandeIdOrderByNoVersionDesc(bcId).orElseThrow().getNoVersion()+1);
        v.setCreateur(responsable(createurId));v.setDateCreation(LocalDateTime.now());v.setMotifAvenant(form.getMotif().trim());v.setStatut(statutVersion("BROUILLON"));
        if(form.getConditions()!=null&&!form.getConditions().isBlank())bc.setConditions(form.getConditions().trim());
        for(BcLigneVersion ancienne:courante.getLignes()){
            BcVersionForm.Ligne e=saisies.get(ancienne.getLigne().getId());if(e==null)throw new IllegalArgumentException("Une ligne est manquante dans l'avenant.");
            if(e.getQuantite()==null||e.getQuantite().signum()<0||e.getPrixUnitaire()==null||e.getPrixUnitaire().signum()<0)throw new IllegalArgumentException("Quantité et prix doivent être positifs ou nuls.");
            TauxTva tva=tvaRepo.findById(e.getTauxTvaId()).orElseThrow(()->new ResourceNotFoundException("Taux de TVA introuvable."));
            ajouterLigneVersion(v,bc,ancienne.getLigne(),e.getQuantite(),e.getPrixUnitaire(),tva);
        }
        return versionRepo.save(v);
    }

    @Transactional
    public void soumettreApprobation(Integer versionId,Integer auteurId){
        BcVersion v=version(versionId);if(!v.getCreateur().getId().equals(auteurId))throw new SecurityException("Seul le créateur de la version peut la soumettre.");
        if(!"BROUILLON".equals(v.getStatut().getLibelle()))throw new IllegalStateException("Seule une version brouillon peut être soumise.");
        if(v.getLignes().isEmpty())throw new IllegalStateException("La version doit comporter au moins une ligne.");
        v.setStatut(statutVersion("EN_APPROBATION"));versionRepo.save(v);
    }

    @Transactional
    public void deciderVersion(Integer versionId,Integer approbateurId,boolean approuver,String motif){
        BcVersion v=version(versionId);if(!"EN_APPROBATION".equals(v.getStatut().getLibelle()))throw new IllegalStateException("La version n'attend pas une approbation.");
        if(v.getCreateur().getId().equals(approbateurId))throw new SecurityException("Le créateur ne peut pas approuver sa propre version.");
        if(!approuver&&(motif==null||motif.isBlank()))throw new IllegalArgumentException("Un motif est obligatoire pour rejeter la version.");
        if(motif!=null&&motif.length()>255)throw new IllegalArgumentException("Le motif ne peut pas dépasser 255 caractères.");
        List<NiveauApprobation> requis=niveauxRequis(total(v));if(requis.isEmpty())throw new IllegalStateException("Aucun niveau d'approbation n'est configuré.");
        List<ApprobationBc> historique=approbationRepo.findByVersionIdOrderByNiveauNiveauAsc(versionId);
        if(historique.stream().anyMatch(a->!a.estApprouvee()))throw new IllegalStateException("Cette version a déjà été rejetée.");
        Set<Integer> faits=new HashSet<>();historique.forEach(a->faits.add(a.getNiveau().getNiveau()));
        NiveauApprobation niveau=requis.stream().filter(n->!faits.contains(n.getNiveau())).findFirst().orElseThrow(()->new IllegalStateException("Tous les niveaux ont déjà approuvé cette version."));
        Responsable acteur=responsable(approbateurId);if(niveau.getRole()==null||acteur.getRole()==null||!niveau.getRole().getId().equals(acteur.getRole().getId()))throw new SecurityException("Votre rôle ne correspond pas au niveau requis : "+niveau.getLibelle()+".");
        ApprobationBc a=new ApprobationBc();a.setVersion(v);a.setCreateur(v.getCreateur());a.setNiveau(niveau);a.setApprobateur(acteur);a.setDecision(approuver?1:2);a.setMotif(motif==null?null:motif.trim());a.setDateDecision(LocalDateTime.now());approbationRepo.save(a);
        if(!approuver)v.setStatut(statutVersion("REJETE"));
        else if(historique.size()+1==requis.size()){
            v.setStatut(statutVersion("APPROUVE"));BonCommande bc=v.getBonCommande();bc.setVersionCourante(v.getNoVersion());bc.setStatutBc(statut("APPROUVE"));bc.setDateEnvoi(null);bcRepo.save(bc);
        }
        versionRepo.save(v);
    }

    @Transactional
    public void envoyer(Integer bcId,Integer acteurId){
        BonCommande bc=commande(bcId);if(!"APPROUVE".equals(bc.getStatutBc().getLibelle()))throw new IllegalStateException("Seul un BC approuvé peut être envoyé.");
        if(bc.getAcheteur().getId().equals(acteurId)==false)throw new SecurityException("Seul l'acheteur responsable du BC peut l'envoyer.");
        BcVersion courante=versionRepo.findByBonCommandeIdOrderByNoVersionDesc(bcId).stream().filter(v->v.getNoVersion().equals(bc.getVersionCourante())).findFirst().orElseThrow();
        if(!"APPROUVE".equals(courante.getStatut().getLibelle()))throw new IllegalStateException("La version courante n'est pas approuvée.");
        bc.setStatutBc(statut("ENVOYE"));bc.setDateEnvoi(LocalDateTime.now());bcRepo.save(bc);
    }

    private BcLigne saveLigne(BonCommande bc,BcLigne l){return ligneRepo.save(l);}
    private void ajouterLigneVersion(BcVersion v,BonCommande bc,BcLigne ligne,BigDecimal qte,BigDecimal prix,TauxTva tva){BcLigneVersion l=new BcLigneVersion();l.setVersion(v);l.setBonCommande(bc);l.setLigne(ligne);l.setQuantite(qte);l.setPrixUnitaire(prix);l.setTauxTva(tva);l.setTauxTvaApplique(tva.getTaux());v.getLignes().add(l);}
    private BigDecimal total(BcVersion v){return v.getLignes().stream().map(l->l.getQuantite().multiply(l.getPrixUnitaire())).reduce(BigDecimal.ZERO,BigDecimal::add);}
    private List<NiveauApprobation> niveauxRequis(BigDecimal montant){List<NiveauApprobation> niveaux=niveauRepo.findAllByOrderByNiveauAsc();if(niveaux.isEmpty())return List.of();NiveauApprobation cible=niveaux.stream().filter(n->n.getMontantMax()==null||montant.compareTo(n.getMontantMax())<=0).findFirst().orElse(niveaux.get(niveaux.size()-1));boolean cumulatif=parametreRepo.findTopByOrderByDateEffetDescIdDesc().map(ParametreApprobation::getCumulatif).orElse(true);return cumulatif?niveaux.stream().filter(n->n.getNiveau()<=cible.getNiveau()).toList():List.of(cible);}
    private Responsable responsable(Integer id){return responsableRepo.findById(id).orElseThrow(()->new ResourceNotFoundException("Responsable introuvable."));}
    private StatutBc statut(String libelle){return statutRepo.findByLibelle(libelle).orElseThrow(()->new IllegalStateException("Statut BC "+libelle+" non initialisé."));}
    private StatutBcVersion statutVersion(String libelle){return statutVersionRepo.findByLibelle(libelle).orElseThrow(()->new IllegalStateException("Statut de version "+libelle+" non initialisé."));}
    private StatutDa daRepoStatus(String libelle){return statutDaRepo.findByLibelle(libelle).orElseThrow(()->new IllegalStateException("Statut DA "+libelle+" non initialisé."));}
}
