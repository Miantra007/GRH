package mg.grh.service.achat;

import mg.grh.dto.achat.ComparaisonProforma;
import mg.grh.dto.achat.ParametreConsultationForm;
import mg.grh.dto.achat.ProformaForm;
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
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/** Module 2 : contrôle du stock par le directeur du service achat, dispatch vers le département
 *  demandeur, puis consultation d'au moins 3 fournisseurs et recommandation par les seuils (KPI).
 *  Guide.md : « le directeur du département achat reçoit toutes les demandes de chaque département,
 *  consulte le stock pour chaque demande ». Le fournisseur peut déposer son offre lui-même. */
@Service
public class ConsultationFournisseurService {
    private final DemandeAchatRepository daRepo; private final ProformaRepository proformaRepo;
    private final FournisseurRepository fournisseurRepo; private final ResponsableRepository responsableRepo;
    private final MouvementStockRepository mouvementRepo; private final StatutStockRepository statutStockRepo;
    private final TypeMouvementRepository typeMouvementRepo; private final StatutDaRepository statutDaRepo;
    private final PrioriteChoixRepository prioriteRepo; private final ParametreConsultationRepository parametreRepo;
    private final DepartementRepository departementRepo;

    public ConsultationFournisseurService(DemandeAchatRepository daRepo, ProformaRepository proformaRepo, FournisseurRepository fournisseurRepo,
            ResponsableRepository responsableRepo, MouvementStockRepository mouvementRepo, StatutStockRepository statutStockRepo,
            TypeMouvementRepository typeMouvementRepo, StatutDaRepository statutDaRepo, PrioriteChoixRepository prioriteRepo,
            ParametreConsultationRepository parametreRepo, DepartementRepository departementRepo) {
        this.daRepo=daRepo; this.proformaRepo=proformaRepo; this.fournisseurRepo=fournisseurRepo; this.responsableRepo=responsableRepo;
        this.mouvementRepo=mouvementRepo; this.statutStockRepo=statutStockRepo; this.typeMouvementRepo=typeMouvementRepo;
        this.statutDaRepo=statutDaRepo; this.prioriteRepo=prioriteRepo; this.parametreRepo=parametreRepo;
        this.departementRepo=departementRepo;
    }

    /** Le département qui porte la fonction achat. */
    @Transactional(readOnly=true)
    public Departement serviceAchat() {
        return departementRepo.findFirstByEstServiceAchatTrue().orElseThrow(() -> new IllegalStateException(
                "Aucun département n'est marqué comme service achat. Exécutez db/achat/migration_directeur_da.sql."));
    }

    /** Vrai si ce responsable est le directeur du département qui porte la fonction achat. */
    @Transactional(readOnly=true)
    public boolean estDirecteurServiceAchat(Integer responsableId) {
        return departementRepo.findFirstByEstServiceAchatTrue().map(d -> d.estDirige(responsableId)).orElse(false);
    }

    @Transactional(readOnly=true)
    public List<DemandeAchat> daAServirStock() { return daRepo.findByStatutDaLibelleOrderByDateSoumissionAsc("SOUMIS").stream().filter(da -> da.getLignes().stream().anyMatch(l -> l.getDateVerifStock()==null)).toList(); }
    @Transactional(readOnly=true)
    public List<DemandeAchat> daAConsulter() { return daRepo.findByStatutDaLibelleOrderByDateSoumissionAsc("SOUMIS").stream().filter(this::estPretePourConsultation).toList(); }
    @Transactional(readOnly=true)
    public DemandeAchat demande(Integer id) {
        DemandeAchat da=daRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Demande d'achat introuvable."));
        chargerLignes(da);
        return da;
    }

    /** spring.jpa.open-in-view est désactivé : les lignes et leur article doivent être chargés
     *  dans la transaction, sinon les pages de détail échouent sur une collection lazy détachée. */
    private void chargerLignes(DemandeAchat da) {
        da.getLignes().forEach(l -> { if (l.getArticle()!=null && l.getArticle().getUnite()!=null) l.getArticle().getUnite().getCode(); });
    }
    @Transactional(readOnly=true)
    public BigDecimal stockDisponible(Integer articleId) { BigDecimal v=mouvementRepo.stockDisponible(articleId); return v==null ? BigDecimal.ZERO : v.max(BigDecimal.ZERO); }
    @Transactional(readOnly=true)
    public Map<Integer, BigDecimal> stocks(DemandeAchat da) { Map<Integer,BigDecimal> result=new HashMap<>(); da.getLignes().forEach(l -> result.put(l.getId(), stockDisponible(l.getArticle().getId()))); return result; }

    /** Vérifie le stock de chaque ligne et dispatche la part disponible vers le stock du département
     *  demandeur ; le solde reste à acheter. Réservé au directeur du service achat. */
    @Transactional
    public void verifierEtDispatcher(Integer daId, Integer directeurAchatId) {
        DemandeAchat da=demande(daId); verifierSoumis(da);
        if (!estDirecteurServiceAchat(directeurAchatId)) throw new SecurityException("Seul le directeur du service achat peut vérifier le stock et dispatcher.");
        if (da.getLignes().stream().allMatch(l -> l.getDateVerifStock()!=null)) throw new IllegalStateException("Le stock de cette DA a déjà été vérifié.");
        Responsable directeur=responsable(directeurAchatId); StatutStock disponible=statutStock("DISPONIBLE"); TypeMouvement dispatch=typeMouvement("SORTIE_DISPATCH");
        for (DaLigne ligne: da.getLignes()) {
            if (ligne.getDateVerifStock()!=null) continue;
            BigDecimal quantiteServie=stockDisponible(ligne.getArticle().getId()).min(ligne.getQuantite());
            ligne.setQuantiteDepuisStock(quantiteServie); ligne.setMagasinierVerif(directeur); ligne.setDateVerifStock(LocalDateTime.now());
            if (quantiteServie.signum()>0) {
                MouvementStock mouvement=new MouvementStock(); mouvement.setArticle(ligne.getArticle()); mouvement.setTypeMouvement(dispatch); mouvement.setStatutStock(disponible);
                mouvement.setQuantite(quantiteServie.negate()); mouvement.setDaLigne(ligne); mouvement.setResponsable(directeur); mouvement.setDateMouvement(LocalDateTime.now());
                mouvement.setDepartementDestination(da.getDepartement());
                mouvement.setCommentaire("Dispatch DA " + da.getNumero() + " vers " + da.getDepartement().getNomDept()); mouvementRepo.save(mouvement);
            }
        }
        if (da.getLignes().stream().allMatch(l -> serviDepuisStock(l).compareTo(l.getQuantite())>=0)) da.setStatutDa(statutDa("SERVIE_STOCK"));
        daRepo.save(da);
    }

    /** Saisie d'une offre par l'acheteur, à partir du pro-forma papier du fournisseur (tâche 2.5). */
    @Transactional
    public Proforma ajouterProforma(Integer daId, Integer acheteurId, ProformaForm form) {
        if (form==null || form.getFournisseurId()==null) throw new IllegalArgumentException("Le fournisseur est obligatoire.");
        Fournisseur fournisseur=fournisseurRepo.findById(form.getFournisseurId()).orElseThrow(() -> new ResourceNotFoundException("Fournisseur introuvable."));
        return creerProforma(daId, fournisseur, responsable(acheteurId), null, form);
    }

    /** Dépôt de son offre par le fournisseur connecté, depuis son espace. */
    @Transactional
    public Proforma deposerProformaFournisseur(Integer daId, Integer compteId, ProformaForm form) {
        Fournisseur fournisseur=fournisseurDuCompte(compteId);
        return creerProforma(daId, fournisseur, null, responsable(compteId), form);
    }

    private Proforma creerProforma(Integer daId, Fournisseur fournisseur, Responsable acheteur, Responsable compteFournisseur, ProformaForm form) {
        DemandeAchat da=demande(daId);
        if (!estPretePourConsultation(da)) throw new IllegalStateException("La DA doit être contrôlée par le service achat et comporter un reliquat à acheter.");
        if (form==null) throw new IllegalArgumentException("Le formulaire est obligatoire.");
        if (!Boolean.TRUE.equals(fournisseur.getActif())) throw new IllegalArgumentException("Ce fournisseur est inactif.");
        if (proformaRepo.existsByDemandeAchatIdAndFournisseurId(daId, fournisseur.getId())) throw new IllegalArgumentException("Un pro-forma est déjà enregistré pour ce fournisseur et cette DA.");
        if (form.getDelaiLivraisonJours()==null || form.getDelaiLivraisonJours()<0 || form.getDelaiPaiementJours()==null || form.getDelaiPaiementJours()<0) throw new IllegalArgumentException("Les délais doivent être positifs ou nuls.");
        if (form.getDateProforma()!=null && form.getDateProforma().isAfter(LocalDate.now())) throw new IllegalArgumentException("La date du pro-forma ne peut pas être dans le futur.");
        Proforma p=new Proforma(); p.setDemandeAchat(da); p.setFournisseur(fournisseur); p.setAcheteur(acheteur); p.setFournisseurSaisie(compteFournisseur); p.setNumeroProforma(form.getNumeroProforma());
        p.setDateProforma(form.getDateProforma()==null ? LocalDate.now() : form.getDateProforma()); p.setDelaiLivraisonJours(form.getDelaiLivraisonJours()); p.setDelaiPaiementJours(form.getDelaiPaiementJours());
        Map<Integer, ProformaForm.Ligne> prixParLigne=new HashMap<>();
        if (form.getLignes()!=null) for (ProformaForm.Ligne ligne: form.getLignes()) if (ligne!=null && ligne.getDaLigneId()!=null) prixParLigne.put(ligne.getDaLigneId(), ligne);
        for (DaLigne daLigne: lignesAacheter(da)) {
            ProformaForm.Ligne prix=prixParLigne.get(daLigne.getId());
            if (prix==null || prix.getPrixUnitaire()==null || prix.getPrixUnitaire().signum()<0) throw new IllegalArgumentException("Saisissez un prix valide pour chaque article restant à acheter.");
            ProformaLigne ligne=new ProformaLigne(); ligne.setProforma(p); ligne.setDemandeAchat(da); ligne.setDaLigne(daLigne); ligne.setQuantite(reliquat(daLigne)); ligne.setPrixUnitaire(prix.getPrixUnitaire()); p.getLignes().add(ligne);
        }
        p=proformaRepo.save(p); actualiserRecommandation(da); return p;
    }

    @Transactional(readOnly=true)
    public List<ComparaisonProforma> comparaison(Integer daId) {
        DemandeAchat da=demande(daId); List<Proforma> offres=proformaRepo.findByDemandeAchatIdOrderByIdAsc(daId); if (offres.isEmpty()) return List.of();
        ParametreConsultation param=parametre(); BigDecimal minTotal=offres.stream().map(this::total).min(BigDecimal::compareTo).orElse(BigDecimal.ZERO);
        int minLiv=offres.stream().mapToInt(Proforma::getDelaiLivraisonJours).min().orElse(0); int maxPaiement=offres.stream().mapToInt(Proforma::getDelaiPaiementJours).max().orElse(0);
        List<ComparaisonProforma> result=new ArrayList<>();
        for (Proforma p: offres) { BigDecimal total=total(p); BigDecimal ecart=total.subtract(minTotal); BigDecimal pct=minTotal.signum()==0 ? BigDecimal.ZERO : ecart.multiply(BigDecimal.valueOf(100)).divide(minTotal, 2, RoundingMode.HALF_UP);
            int eLiv=p.getDelaiLivraisonJours()-minLiv, ePay=maxPaiement-p.getDelaiPaiementJours();
            result.add(new ComparaisonProforma(p,total,ecart,pct,eLiv,ePay,pct.compareTo(param.getSeuilEcartPrixPct())>0,eLiv>param.getSeuilEcartDelaiLivraisonJ(),ePay>param.getSeuilEcartDelaiPaiementJ())); }
        return result;
    }

    @Transactional
    public void definirPriorite(Integer daId, String libelle) {
        DemandeAchat da=demande(daId); verifierSoumis(da);
        if (!("DELAI".equals(libelle) || "MARGE".equals(libelle))) throw new IllegalArgumentException("Priorité invalide.");
        da.setPrioriteChoix(prioriteRepo.findByLibelle(libelle).orElseThrow(() -> new IllegalStateException("Priorité non initialisée."))); daRepo.save(da); actualiserRecommandation(da);
    }

    @Transactional
    public void enregistrerParametres(Integer responsableId, ParametreConsultationForm form) {
        if (form==null || form.getNbMinFournisseurs()==null || form.getNbMinFournisseurs()<3 || form.getSeuilEcartPrixPct()==null || form.getSeuilEcartPrixPct().signum()<0 || form.getSeuilEcartDelaiLivraisonJ()==null || form.getSeuilEcartDelaiLivraisonJ()<0 || form.getSeuilEcartDelaiPaiementJ()==null || form.getSeuilEcartDelaiPaiementJ()<0) throw new IllegalArgumentException("Au moins 3 fournisseurs sont obligatoires et les seuils doivent être positifs ou nuls.");
        ParametreConsultation p=new ParametreConsultation(); p.setNbMinFournisseurs(form.getNbMinFournisseurs()); p.setSeuilEcartPrixPct(form.getSeuilEcartPrixPct()); p.setSeuilEcartDelaiLivraisonJ(form.getSeuilEcartDelaiLivraisonJ()); p.setSeuilEcartDelaiPaiementJ(form.getSeuilEcartDelaiPaiementJ()); p.setDateEffet(LocalDate.now()); p.setResponsable(responsable(responsableId)); parametreRepo.save(p);
    }
    /** Le fournisseur rattaché à ce compte de connexion. */
    @Transactional(readOnly=true)
    public Fournisseur fournisseurDuCompte(Integer compteId) {
        return fournisseurRepo.findByCompteId(compteId).orElseThrow(() -> new SecurityException(
                "Votre compte n'est rattaché à aucun fournisseur. Contactez le service achat."));
    }

    /** Les consultations ouvertes, vues par un fournisseur : il ne voit que les articles à fournir,
     *  jamais les offres de ses concurrents. */
    @Transactional(readOnly=true)
    public List<DemandeAchat> consultationsOuvertesPourFournisseur(Integer compteId) {
        fournisseurDuCompte(compteId);
        return daAConsulter();
    }

    /** L'offre déjà déposée par ce fournisseur sur cette DA, ou null. */
    @Transactional(readOnly=true)
    public Proforma monOffre(Integer daId, Integer fournisseurId) {
        Proforma offre=proformaRepo.findByDemandeAchatIdAndFournisseurId(daId, fournisseurId).orElse(null);
        // Même raison : la page affiche les lignes de l'offre et l'article de chaque ligne.
        if (offre!=null) offre.getLignes().forEach(l -> {
            if (l.getDaLigne()!=null && l.getDaLigne().getArticle()!=null && l.getDaLigne().getArticle().getUnite()!=null) {
                l.getDaLigne().getArticle().getUnite().getCode();
            }
        });
        return offre;
    }

    /** Les lignes de la DA qui restent à acheter après dispatch du stock. */
    @Transactional(readOnly=true)
    public List<DaLigne> lignesRestantAacheter(DemandeAchat da) { return lignesAacheter(da); }

    /** Vrai si la DA est ouverte à la consultation des fournisseurs. */
    @Transactional(readOnly=true)
    public boolean ouverteALaConsultation(DemandeAchat da) { return estPretePourConsultation(da); }

    @Transactional(readOnly=true) public ParametreConsultation parametreCourant() { return parametre(); }
    @Transactional(readOnly=true) public List<Fournisseur> fournisseursActifs() { return fournisseurRepo.findByActifTrueOrderByNomAsc(); }
    @Transactional(readOnly=true) public List<Proforma> proformas(Integer daId) { return proformaRepo.findByDemandeAchatIdOrderByIdAsc(daId); }

    private void actualiserRecommandation(DemandeAchat da) {
        List<Proforma> offres=proformaRepo.findByDemandeAchatIdOrderByIdAsc(da.getId()); if (offres.size()<parametre().getNbMinFournisseurs()) { da.setProformaPropose(null); daRepo.save(da); return; }
        Comparator<Proforma> ordre = da.getPrioriteChoix()!=null && "MARGE".equals(da.getPrioriteChoix().getLibelle())
                ? Comparator.comparing(this::total).thenComparing(Proforma::getDelaiPaiementJours, Comparator.reverseOrder()).thenComparing(Proforma::getDelaiLivraisonJours)
                : Comparator.comparing(Proforma::getDelaiLivraisonJours).thenComparing(this::total).thenComparing(Proforma::getDelaiPaiementJours, Comparator.reverseOrder());
        da.setProformaPropose(offres.stream().min(ordre).orElse(null)); daRepo.save(da);
    }
    private boolean estPretePourConsultation(DemandeAchat da) { return da.getLignes().stream().allMatch(l -> l.getDateVerifStock()!=null) && da.getLignes().stream().anyMatch(l -> reliquat(l).signum()>0); }
    private List<DaLigne> lignesAacheter(DemandeAchat da) { return da.getLignes().stream().filter(l -> reliquat(l).signum()>0).toList(); }
    private BigDecimal reliquat(DaLigne l) { return l.getQuantite().subtract(serviDepuisStock(l)); }
    private BigDecimal serviDepuisStock(DaLigne l) { return l.getQuantiteDepuisStock()==null ? BigDecimal.ZERO : l.getQuantiteDepuisStock(); }
    private BigDecimal total(Proforma p) { return p.getLignes().stream().map(l -> l.getQuantite().multiply(l.getPrixUnitaire())).reduce(BigDecimal.ZERO, BigDecimal::add); }
    private void verifierSoumis(DemandeAchat da) { if (da.getStatutDa()==null || !"SOUMIS".equals(da.getStatutDa().getLibelle())) throw new IllegalStateException("La DA doit être au statut SOUMIS."); }
    private Responsable responsable(Integer id) { return responsableRepo.findById(id).orElseThrow(() -> new ResourceNotFoundException("Responsable introuvable.")); }
    private StatutStock statutStock(String s) { return statutStockRepo.findByLibelle(s).orElseThrow(() -> new IllegalStateException("Statut de stock " + s + " non initialisé.")); }
    private TypeMouvement typeMouvement(String s) { return typeMouvementRepo.findByLibelle(s).orElseThrow(() -> new IllegalStateException("Type de mouvement " + s + " non initialisé.")); }
    private StatutDa statutDa(String s) { return statutDaRepo.findByLibelle(s).orElseThrow(() -> new IllegalStateException("Statut DA " + s + " non initialisé.")); }
    private ParametreConsultation parametre() { return parametreRepo.findTopByOrderByDateEffetDescIdDesc().orElseThrow(() -> new IllegalStateException("Les paramètres de consultation doivent être initialisés.")); }
}
