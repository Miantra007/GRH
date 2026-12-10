package mg.grh;

import mg.grh.dto.achat.LigneRapprochement;
import mg.grh.dto.achat.ResultatRapprochement;
import mg.grh.model.achat.*;
import mg.grh.repository.ResponsableRepository;
import mg.grh.repository.achat.*;
import mg.grh.service.achat.FactureAchatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * Module 7 : rapprochement à 3 pièces, sur l'exemple du document
 * (BC de 100, 55 acceptées en réception, facture de 60 à 10 000 Ar, TVA 20 %).
 */
class RapprochementFactureTest {

    private FactureFournisseurRepository factureRepo;
    private FactureLigneRepository factureLigneRepo;
    private ToleranceFactureRepository toleranceRepo;
    private BcVersionRepository versionRepo;
    private BrLigneRepository brLigneRepo;
    private FactureAchatService service;

    private BonCommande bc;
    private BcLigne bcLigne;

    private static BigDecimal d(String v) { return new BigDecimal(v); }

    @BeforeEach
    void setUp() {
        factureRepo = mock(FactureFournisseurRepository.class);
        factureLigneRepo = mock(FactureLigneRepository.class);
        toleranceRepo = mock(ToleranceFactureRepository.class);
        versionRepo = mock(BcVersionRepository.class);
        brLigneRepo = mock(BrLigneRepository.class);

        service = new FactureAchatService(factureRepo, factureLigneRepo, toleranceRepo,
                mock(BonCommandeRepository.class), mock(BcLigneRepository.class), versionRepo, brLigneRepo,
                mock(BonReceptionRepository.class), mock(StatutRapprochementRepository.class),
                mock(StatutPaiementRepository.class), mock(TauxTvaRepository.class), mock(ResponsableRepository.class));

        Article article = new Article(); article.setDesignation("Article X");
        bc = new BonCommande(); bc.setId(7); bc.setNumero("BC-2026-00007"); bc.setVersionCourante(1);
        bcLigne = new BcLigne(); bcLigne.setId(3); bcLigne.setBonCommande(bc); bcLigne.setArticle(article);

        TauxTva tva = new TauxTva(); tva.setId(1); tva.setLibelle("TVA 20 %"); tva.setTaux(d("20"));

        // version courante du BC : 100 unités à 10 000 Ar
        BcVersion v1 = new BcVersion(); v1.setId(11); v1.setBonCommande(bc); v1.setNoVersion(1);
        BcLigneVersion lv = new BcLigneVersion();
        lv.setVersion(v1); lv.setBonCommande(bc); lv.setLigne(bcLigne);
        lv.setQuantite(d("100")); lv.setPrixUnitaire(d("10000")); lv.setTauxTva(tva); lv.setTauxTvaApplique(d("20"));
        v1.getLignes().add(lv);
        when(versionRepo.findByBonCommandeIdOrderByNoVersionDesc(7)).thenReturn(List.of(v1));

        // tolérances nulles, comme dans le schéma livré
        tolerances("0", "0");
    }

    private void tolerances(String prix, String qte) {
        ToleranceFacture t = new ToleranceFacture();
        t.setTolerancePrixPct(d(prix)); t.setToleranceQtePct(d(qte));
        when(toleranceRepo.findTopByOrderByDateEffetDescIdDesc()).thenReturn(Optional.of(t));
    }

    private FactureFournisseur facture(String qteFacturee, String prixFacture) {
        TauxTva tva = new TauxTva(); tva.setId(1); tva.setTaux(d("20"));
        FactureFournisseur f = new FactureFournisseur();
        f.setId(99); f.setBonCommande(bc); f.setNumeroFacture("F-001");
        FactureLigne fl = new FactureLigne();
        fl.setFacture(f); fl.setBonCommande(bc); fl.setBcLigne(bcLigne);
        fl.setQuantiteFacturee(d(qteFacturee)); fl.setPrixUnitaire(d(prixFacture));
        fl.setTauxTva(tva); fl.setTauxTvaApplique(d("20"));
        f.getLignes().add(fl);
        when(factureRepo.findById(99)).thenReturn(Optional.of(f));
        return f;
    }

    @Test
    void facture60AlorsQue55Acceptees_bloqueLes5EnTrop_etCalculeHtTvaTtcSurLeFacturable() {
        when(brLigneRepo.cumulAccepte(3)).thenReturn(d("55"));
        when(factureLigneRepo.cumulDejaFacture(eq(3), any())).thenReturn(BigDecimal.ZERO);
        facture("60", "10000");

        ResultatRapprochement r = service.rapprochement(99);

        assertFalse(r.isConforme(), "la facture dépasse la quantité acceptée : elle doit être non conforme");
        LigneRapprochement l = r.getLignes().get(0);
        assertEquals(0, l.getQteFacturable().compareTo(d("55")));
        assertEquals(0, l.getEcartQte().compareTo(d("5")), "5 unités en trop");
        assertTrue(l.isAlerteQte());
        assertFalse(l.isAlertePrix());

        // 55 x 10 000 = 550 000 HT ; TVA 20 % = 110 000 ; TTC = 660 000
        assertEquals(0, r.getMontantHt().compareTo(d("550000")));
        assertEquals(0, r.getMontantTva().compareTo(d("110000")));
        assertEquals(0, r.getMontantTtc().compareTo(d("660000")));
        // 5 unités excédentaires = 50 000 Ar HT bloquées
        assertEquals(0, r.getMontantBloqueHt().compareTo(d("50000")));
        assertEquals(0, r.getMontantFactureHt().compareTo(d("600000")));
        assertNotNull(r.getMotifBlocage());
    }

    @Test
    void factureEgaleAuAccepte_estConforme() {
        when(brLigneRepo.cumulAccepte(3)).thenReturn(d("55"));
        when(factureLigneRepo.cumulDejaFacture(eq(3), any())).thenReturn(BigDecimal.ZERO);
        facture("55", "10000");

        ResultatRapprochement r = service.rapprochement(99);

        assertTrue(r.isConforme());
        assertNull(r.getMotifBlocage());
        assertEquals(0, r.getMontantHt().compareTo(d("550000")));
        assertEquals(0, r.getMontantBloqueHt().compareTo(BigDecimal.ZERO));
    }

    @Test
    void prixFactureSuperieurAuBcHorsTolerance_bloqueEtNeRetientQueLePrixDuBc() {
        when(brLigneRepo.cumulAccepte(3)).thenReturn(d("55"));
        when(factureLigneRepo.cumulDejaFacture(eq(3), any())).thenReturn(BigDecimal.ZERO);
        facture("55", "11000");   // +10 % par rapport au BC

        ResultatRapprochement r = service.rapprochement(99);

        LigneRapprochement l = r.getLignes().get(0);
        assertTrue(l.isAlertePrix());
        assertEquals(0, l.getEcartPrixPct().compareTo(d("10.00")));
        assertFalse(r.isConforme());
        assertEquals(0, r.getMontantHt().compareTo(d("550000")), "seul le prix du BC est justifié");
        assertEquals(0, r.getMontantBloqueHt().compareTo(d("55000")));
    }

    @Test
    void memeEcartDePrixDansLaTolerance_passeConforme() {
        tolerances("10", "0");
        when(brLigneRepo.cumulAccepte(3)).thenReturn(d("55"));
        when(factureLigneRepo.cumulDejaFacture(eq(3), any())).thenReturn(BigDecimal.ZERO);
        facture("55", "11000");

        ResultatRapprochement r = service.rapprochement(99);

        assertTrue(r.isConforme());
        assertEquals(0, r.getMontantHt().compareTo(d("605000")));
    }

    @Test
    void quantiteDejaFactureeParUneAutreFacture_reduitLeFacturable() {
        when(brLigneRepo.cumulAccepte(3)).thenReturn(d("55"));
        when(factureLigneRepo.cumulDejaFacture(eq(3), any())).thenReturn(d("55"));
        facture("55", "10000");

        ResultatRapprochement r = service.rapprochement(99);

        assertFalse(r.isConforme(), "tout a déjà été facturé : ce serait un doublon");
        assertEquals(0, r.getLignes().get(0).getQteFacturable().compareTo(BigDecimal.ZERO));
        assertEquals(0, r.getMontantHt().compareTo(BigDecimal.ZERO));
    }

    @Test
    void rienAccepteEnReception_riennEstFacturable() {
        when(brLigneRepo.cumulAccepte(3)).thenReturn(BigDecimal.ZERO);
        when(factureLigneRepo.cumulDejaFacture(eq(3), any())).thenReturn(BigDecimal.ZERO);
        facture("10", "10000");

        ResultatRapprochement r = service.rapprochement(99);

        assertFalse(r.isConforme());
        assertEquals(0, r.getMontantHt().compareTo(BigDecimal.ZERO));
        assertEquals(0, r.getMontantBloqueHt().compareTo(d("100000")));
    }
}
