package mg.grh;

import mg.grh.model.Departement;
import mg.grh.model.Responsable;
import mg.grh.model.achat.*;
import mg.grh.repository.DepartementRepository;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import mg.grh.service.achat.ConsultationFournisseurService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Module 2, règle de Guide.md : « directeur departement achat -> recoit tous les demandes de chaque
 * departement -> consulte stock pour chaque demande [...] Si oui -> bouton dispatch stock vers le
 * stock du departement ».
 *
 * Le contrôle du stock et le dispatch appartiennent au directeur du service achat, et le mouvement
 * de dispatch porte le département destinataire.
 */
class DispatchStockDirecteurAchatTest {

    private static final int ID_DIRECTEUR_ACHAT = 50;
    private static final int ID_MAGASINIER = 60;

    private DemandeAchatRepository daRepo;
    private MouvementStockRepository mouvementRepo;
    private DepartementRepository departementRepo;
    private ConsultationFournisseurService service;

    private Departement informatique;

    @BeforeEach
    void setUp() {
        daRepo = mock(DemandeAchatRepository.class);
        mouvementRepo = mock(MouvementStockRepository.class);
        departementRepo = mock(DepartementRepository.class);
        ResponsableRepository responsableRepo = mock(ResponsableRepository.class);
        StatutStockRepository statutStockRepo = mock(StatutStockRepository.class);
        TypeMouvementRepository typeMouvementRepo = mock(TypeMouvementRepository.class);
        StatutDaRepository statutDaRepo = mock(StatutDaRepository.class);

        service = new ConsultationFournisseurService(daRepo, mock(ProformaRepository.class),
                mock(FournisseurRepository.class), responsableRepo, mouvementRepo, statutStockRepo,
                typeMouvementRepo, statutDaRepo, mock(PrioriteChoixRepository.class),
                mock(ParametreConsultationRepository.class), departementRepo);

        informatique = departement(1, "Informatique", null);
        Departement achat = departement(2, "Achat", responsable(ID_DIRECTEUR_ACHAT));
        achat.setEstServiceAchat(true);

        when(departementRepo.findFirstByEstServiceAchatTrue()).thenReturn(Optional.of(achat));
        when(responsableRepo.findById(anyInt())).thenAnswer(i -> Optional.of(responsable(i.getArgument(0))));
        when(statutStockRepo.findByLibelle("DISPONIBLE")).thenReturn(Optional.of(statutStock()));
        when(typeMouvementRepo.findByLibelle("SORTIE_DISPATCH")).thenReturn(Optional.of(typeMouvement()));
        when(statutDaRepo.findByLibelle("SERVIE_STOCK")).thenReturn(Optional.of(statutDa(6, "SERVIE_STOCK")));
        when(daRepo.save(any(DemandeAchat.class))).thenAnswer(i -> i.getArgument(0));
    }

    @Test
    void leDirecteurDuServiceAchatEstReconnu() {
        assertTrue(service.estDirecteurServiceAchat(ID_DIRECTEUR_ACHAT));
        assertFalse(service.estDirecteurServiceAchat(ID_MAGASINIER));
    }

    @Test
    void leMagasinierNePeutPlusDispatcher() {
        DemandeAchat da = daSoumise();

        SecurityException e = assertThrows(SecurityException.class,
                () -> service.verifierEtDispatcher(da.getId(), ID_MAGASINIER));
        assertTrue(e.getMessage().contains("directeur du service achat"));
        verify(mouvementRepo, never()).save(any(MouvementStock.class));
    }

    @Test
    void leDispatchEnregistreLeDepartementDestinataire() {
        DemandeAchat da = daSoumise();
        when(mouvementRepo.stockDisponible(1)).thenReturn(new BigDecimal("40"));

        service.verifierEtDispatcher(da.getId(), ID_DIRECTEUR_ACHAT);

        ArgumentCaptor<MouvementStock> capture = ArgumentCaptor.forClass(MouvementStock.class);
        verify(mouvementRepo).save(capture.capture());
        MouvementStock mouvement = capture.getValue();

        assertNotNull(mouvement.getDepartementDestination(), "le dispatch va vers le stock du département");
        assertEquals("Informatique", mouvement.getDepartementDestination().getNomDept());
        // 10 demandées, 40 en stock : on ne sort que les 10 demandées, en négatif (sortie).
        assertEquals(0, mouvement.getQuantite().compareTo(new BigDecimal("-10")));
        assertEquals(ID_DIRECTEUR_ACHAT, mouvement.getResponsable().getId());
    }

    @Test
    void sansStockAucunMouvementEtLaLigneResteAacheter() {
        DemandeAchat da = daSoumise();
        when(mouvementRepo.stockDisponible(1)).thenReturn(BigDecimal.ZERO);

        service.verifierEtDispatcher(da.getId(), ID_DIRECTEUR_ACHAT);

        verify(mouvementRepo, never()).save(any(MouvementStock.class));
        DaLigne ligne = da.getLignes().get(0);
        assertEquals(0, ligne.getQuantiteDepuisStock().compareTo(BigDecimal.ZERO));
        assertNotNull(ligne.getDateVerifStock(), "la ligne est contrôlée même sans stock");
        assertTrue(service.ouverteALaConsultation(da), "la DA passe en consultation fournisseurs");
    }

    @Test
    void leStockSuffisantSoldeLaDemande() {
        DemandeAchat da = daSoumise();
        when(mouvementRepo.stockDisponible(1)).thenReturn(new BigDecimal("10"));

        service.verifierEtDispatcher(da.getId(), ID_DIRECTEUR_ACHAT);

        assertEquals("SERVIE_STOCK", da.getStatutDa().getLibelle());
        assertFalse(service.ouverteALaConsultation(da), "rien à acheter : pas de consultation");
    }

    @Test
    void unSecondControleEstRefuse() {
        DemandeAchat da = daSoumise();
        when(mouvementRepo.stockDisponible(1)).thenReturn(new BigDecimal("10"));
        service.verifierEtDispatcher(da.getId(), ID_DIRECTEUR_ACHAT);

        assertThrows(IllegalStateException.class, () -> service.verifierEtDispatcher(da.getId(), ID_DIRECTEUR_ACHAT));
    }

    // ------------------------------------------------------------------ fabriques

    private DemandeAchat daSoumise() {
        DemandeAchat da = new DemandeAchat();
        da.setId(1);
        da.setNumero("DA-2026-00001");
        da.setDepartement(informatique);
        da.setCreateur(responsable(10));
        da.setStatutDa(statutDa(2, "SOUMIS"));

        Article article = new Article();
        article.setId(1);
        article.setDesignation("Souris");
        DaLigne ligne = new DaLigne();
        ligne.setId(1);
        ligne.setDemandeAchat(da);
        ligne.setArticle(article);
        ligne.setQuantite(new BigDecimal("10"));
        da.getLignes().add(ligne);

        when(daRepo.findById(da.getId())).thenReturn(Optional.of(da));
        return da;
    }

    private Departement departement(Integer id, String nom, Responsable directeur) {
        Departement d = new Departement();
        d.setId(id);
        d.setNomDept(nom);
        d.setDirecteur(directeur);
        return d;
    }

    private Responsable responsable(Integer id) {
        Responsable r = new Responsable();
        r.setId(id);
        r.setEmail("user" + id + "@entreprise.mg");
        return r;
    }

    private StatutStock statutStock() {
        StatutStock s = new StatutStock();
        s.setId(1);
        s.setLibelle("DISPONIBLE");
        return s;
    }

    private TypeMouvement typeMouvement() {
        TypeMouvement t = new TypeMouvement();
        t.setId(2);
        t.setLibelle("SORTIE_DISPATCH");
        return t;
    }

    private StatutDa statutDa(Integer id, String libelle) {
        StatutDa s = new StatutDa();
        s.setId(id);
        s.setLibelle(libelle);
        return s;
    }
}
