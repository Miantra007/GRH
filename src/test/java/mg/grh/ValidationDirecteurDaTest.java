package mg.grh;

import mg.grh.model.Departement;
import mg.grh.model.Responsable;
import mg.grh.model.achat.Article;
import mg.grh.model.achat.DaLigne;
import mg.grh.model.achat.DemandeAchat;
import mg.grh.model.achat.StatutDa;
import mg.grh.model.achat.TypeDemande;
import mg.grh.repository.DepartementRepository;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import mg.grh.service.achat.DemandeAchatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Module 1, règle de Guide.md : « responsable departement -> envoie des demandes vers directeur
 * departement ; directeur departement recoit demande et valide ».
 *
 * Le valideur est le DIRECTEUR du département, pas son responsable, et la validation vaut pour
 * toutes les demandes — MP comme HMP — avant toute soumission au service achat.
 */
class ValidationDirecteurDaTest {

    private static final int ID_RESPONSABLE = 10;   // émet la demande
    private static final int ID_DIRECTEUR = 20;     // valide la demande
    private static final int ID_TIERS = 30;         // ni l'un ni l'autre

    private DemandeAchatRepository demandeRepo;
    private DepartementRepository departementRepo;
    private ResponsableRepository responsableRepo;
    private StatutDaRepository statutRepo;
    private DemandeAchatService service;

    private Departement informatique;

    @BeforeEach
    void setUp() {
        demandeRepo = mock(DemandeAchatRepository.class);
        departementRepo = mock(DepartementRepository.class);
        responsableRepo = mock(ResponsableRepository.class);
        statutRepo = mock(StatutDaRepository.class);

        service = new DemandeAchatService(demandeRepo, mock(TypeDemandeRepository.class), statutRepo,
                departementRepo, mock(CentreCoutRepository.class), responsableRepo,
                mock(ArticleRepository.class), mock(PrioriteChoixRepository.class));

        informatique = departement("Informatique", responsable(ID_RESPONSABLE), responsable(ID_DIRECTEUR));

        when(responsableRepo.findById(anyInt())).thenAnswer(i -> Optional.of(responsable(i.getArgument(0))));
        when(demandeRepo.save(any(DemandeAchat.class))).thenAnswer(i -> i.getArgument(0));
        when(statutRepo.findByLibelle("SOUMIS")).thenReturn(Optional.of(statut(2, "SOUMIS")));
        // Aucun département n'est marqué service achat dans ces scénarios.
        when(departementRepo.findFirstByEstServiceAchatTrue()).thenReturn(Optional.empty());
    }

    // ------------------------------------------------------------------ validation

    @Test
    void leDirecteurDuDepartementValideUneDaHmp() {
        DemandeAchat da = brouillon("HMP");

        service.validerParDirecteur(da.getId(), ID_DIRECTEUR);

        assertTrue(da.estValideeParDirecteur());
        assertEquals(ID_DIRECTEUR, da.getDirecteur().getId());
        assertNotNull(da.getDateValidationDirecteur());
    }

    @Test
    void leDirecteurValideAussiUneDaMp() {
        // L'ancienne règle ne faisait valider que les HMP. Guide.md ne fait pas cette distinction.
        DemandeAchat da = brouillon("MP");

        assertDoesNotThrow(() -> service.validerParDirecteur(da.getId(), ID_DIRECTEUR));
        assertTrue(da.estValideeParDirecteur());
    }

    @Test
    void leResponsableDuDepartementNeValidePlus() {
        DemandeAchat da = brouillon("HMP");
        // La DA est émise par un autre agent du service : le garde « créateur » ne masque pas
        // celui du directeur, c'est bien la qualité de directeur qui manque au responsable.
        da.setCreateur(responsable(ID_TIERS));

        SecurityException e = assertThrows(SecurityException.class,
                () -> service.validerParDirecteur(da.getId(), ID_RESPONSABLE));
        assertTrue(e.getMessage().contains("directeur"));
        assertFalse(da.estValideeParDirecteur());
    }

    @Test
    void unTiersNeValidePas() {
        DemandeAchat da = brouillon("HMP");

        assertThrows(SecurityException.class, () -> service.validerParDirecteur(da.getId(), ID_TIERS));
    }

    @Test
    void leCreateurNeValidePasSaPropreDa() {
        DemandeAchat da = brouillon("HMP");
        da.setCreateur(responsable(ID_DIRECTEUR));   // le directeur est aussi le demandeur

        assertThrows(SecurityException.class, () -> service.validerParDirecteur(da.getId(), ID_DIRECTEUR));
    }

    @Test
    void laDoubleValidationEstRefusee() {
        DemandeAchat da = brouillon("HMP");
        service.validerParDirecteur(da.getId(), ID_DIRECTEUR);

        assertThrows(IllegalStateException.class, () -> service.validerParDirecteur(da.getId(), ID_DIRECTEUR));
    }

    @Test
    void unDepartementSansDirecteurDonneUnMessageExplicite() {
        DemandeAchat da = brouillon("HMP");
        da.getDepartement().setDirecteur(null);

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.validerParDirecteur(da.getId(), ID_DIRECTEUR));
        assertTrue(e.getMessage().contains("n'a pas de directeur"));
    }

    // ------------------------------------------------------------------ soumission

    @Test
    void laSoumissionEstRefuseeSansValidationDuDirecteur() {
        DemandeAchat da = brouillon("MP");

        IllegalStateException e = assertThrows(IllegalStateException.class,
                () -> service.soumettre(da.getId(), ID_RESPONSABLE));
        assertTrue(e.getMessage().contains("directeur"));
        assertNull(da.getDateSoumission());
    }

    @Test
    void laSoumissionPasseApresValidationDuDirecteur() {
        DemandeAchat da = brouillon("MP");
        service.validerParDirecteur(da.getId(), ID_DIRECTEUR);

        service.soumettre(da.getId(), ID_RESPONSABLE);

        assertEquals("SOUMIS", da.getStatutDa().getLibelle());
        assertNotNull(da.getDateSoumission());
    }

    // ------------------------------------------------------------------ liste à valider

    @Test
    void laListeAValiderEcarteLesDaQueLeDirecteurACreeesLuiMeme() {
        DemandeAchat aValider = brouillon("HMP");
        DemandeAchat siennePropre = brouillon("HMP");
        siennePropre.setId(2);
        siennePropre.setCreateur(responsable(ID_DIRECTEUR));
        when(demandeRepo.findByDepartementDirecteurIdAndStatutDaLibelleOrderByDateCreationAsc(ID_DIRECTEUR, "BROUILLON"))
                .thenReturn(List.of(aValider, siennePropre));

        List<DemandeAchat> resultat = service.aValiderParDirecteur(ID_DIRECTEUR);

        assertEquals(1, resultat.size());
        assertEquals(aValider.getId(), resultat.get(0).getId());
    }

    @Test
    void laListeAValiderEcarteLesDaDejaValidees() {
        DemandeAchat dejaValidee = brouillon("HMP");
        service.validerParDirecteur(dejaValidee.getId(), ID_DIRECTEUR);
        when(demandeRepo.findByDepartementDirecteurIdAndStatutDaLibelleOrderByDateCreationAsc(ID_DIRECTEUR, "BROUILLON"))
                .thenReturn(List.of(dejaValidee));

        assertTrue(service.aValiderParDirecteur(ID_DIRECTEUR).isEmpty());
    }

    // ------------------------------------------------------------------ fabriques

    /** DA en brouillon, complète, émise par le responsable du département Informatique. */
    private DemandeAchat brouillon(String type) {
        DemandeAchat da = new DemandeAchat();
        da.setId(1);
        da.setNumero("DA-2026-00001");
        da.setTypeDemande(typeDemande(type));
        da.setDepartement(informatique);
        da.setCreateur(responsable(ID_RESPONSABLE));
        da.setStatutDa(statut(1, "BROUILLON"));
        da.setJustification("Besoin du service");
        da.setDateSouhaitee(LocalDate.now().plusDays(7));
        da.getLignes().add(ligne(da));
        when(demandeRepo.findById(da.getId())).thenReturn(Optional.of(da));
        return da;
    }

    private DaLigne ligne(DemandeAchat da) {
        Article article = new Article();
        article.setId(1);
        article.setDesignation("Souris");
        DaLigne ligne = new DaLigne();
        ligne.setId(1);
        ligne.setDemandeAchat(da);
        ligne.setArticle(article);
        ligne.setQuantite(new BigDecimal("10"));
        return ligne;
    }

    private Departement departement(String nom, Responsable resp, Responsable dir) {
        Departement d = new Departement();
        d.setId(1);
        d.setNomDept(nom);
        d.setResponsable(resp);
        d.setDirecteur(dir);
        return d;
    }

    private Responsable responsable(Integer id) {
        Responsable r = new Responsable();
        r.setId(id);
        r.setEmail("user" + id + "@entreprise.mg");
        return r;
    }

    private TypeDemande typeDemande(String libelle) {
        TypeDemande t = new TypeDemande();
        t.setId("MP".equals(libelle) ? 1 : 2);
        t.setLibelle(libelle);
        return t;
    }

    private StatutDa statut(Integer id, String libelle) {
        StatutDa s = new StatutDa();
        s.setId(id);
        s.setLibelle(libelle);
        return s;
    }
}
