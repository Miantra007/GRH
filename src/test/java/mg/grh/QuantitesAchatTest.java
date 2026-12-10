package mg.grh;

import mg.grh.model.achat.Article;
import mg.grh.model.achat.BcLigne;
import mg.grh.model.achat.DaLigne;
import mg.grh.model.achat.Reclamation;
import mg.grh.model.achat.ReponseReclamation;
import mg.grh.model.achat.ref.SolutionProposee;
import mg.grh.model.achat.ref.StatutReclamation;
import mg.grh.repository.achat.*;
import mg.grh.service.achat.QuantitesAchatService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Règles de quantités du processus d'achat (exemples du document de spécification). */
class QuantitesAchatTest {

    private MouvementStockRepository mouvements;
    private BrLigneRepository brLignes;
    private SurplusReceptionRepository surplus;
    private ReclamationRepository reclamations;
    private BcLigneRepository bcLignes;
    private QuantitesAchatService q;

    @BeforeEach
    void init() {
        mouvements = mock(MouvementStockRepository.class);
        brLignes = mock(BrLigneRepository.class);
        surplus = mock(SurplusReceptionRepository.class);
        reclamations = mock(ReclamationRepository.class);
        bcLignes = mock(BcLigneRepository.class);
        q = new QuantitesAchatService(mouvements, brLignes, surplus, reclamations, mock(FactureLigneRepository.class), bcLignes,
                mock(DaLigneRepository.class));
        when(surplus.somme(anyLong(), anyString())).thenReturn(BigDecimal.ZERO);
        when(reclamations.findByBcLigneId(anyLong())).thenReturn(List.of());
    }

    private static BigDecimal d(String v) { return new BigDecimal(v); }

    private static BcLigne ligneBc(long id, String commandee) {
        Article a = new Article();
        a.setId(1L);
        a.setDesignation("Souris");
        DaLigne da = new DaLigne();
        da.setArticle(a);
        BcLigne l = new BcLigne();
        l.setId(id);
        l.setDaLigne(da);
        l.setQuantite(d(commandee));
        return l;
    }

    private static Reclamation reclamation(String quantite, String statut, String solution) {
        Reclamation r = new Reclamation();
        r.setQuantite(d(quantite));
        StatutReclamation s = new StatutReclamation();
        s.setCode(statut);
        r.setStatut(s);
        if (solution != null) {
            SolutionProposee sp = new SolutionProposee();
            sp.setCode(solution);
            ReponseReclamation rep = new ReponseReclamation();
            rep.setSolutionProposee(sp);
            r.getReponses().add(rep);
        }
        return r;
    }

    @Test
    void livraisonPartielle_10Commandees_7Acceptees_RlaDe3() {
        BcLigne l = ligneBc(1, "10");
        when(brLignes.accepteeValidee(1L)).thenReturn(d("7"));
        assertEquals(0, q.conforme(l).compareTo(d("7")));
        assertEquals(0, q.rla(l).compareTo(d("3")));
    }

    @Test
    void surplusAccepte_LeRlaNeDevientJamaisNegatif() {
        BcLigne l = ligneBc(2, "10");
        when(brLignes.accepteeValidee(2L)).thenReturn(d("10"));
        when(surplus.somme(2L, "ACCEPTE")).thenReturn(d("2"));
        assertEquals(0, q.conforme(l).compareTo(d("12")));
        assertEquals(0, q.rla(l).signum());
    }

    @Test
    void deuxSourisDefectueuses_RemplacementAttendu_RlaDe2() {
        BcLigne l = ligneBc(3, "10");
        when(brLignes.accepteeValidee(3L)).thenReturn(d("10"));
        when(reclamations.findByBcLigneId(3L)).thenReturn(List.of(reclamation("2", "REMPLACEMENT_EN_ATTENTE", "REMPLACEMENT")));
        assertEquals(0, q.conforme(l).compareTo(d("8")));
        assertEquals(0, q.rla(l).compareTo(d("2")));
    }

    @Test
    void remplacementRecu_LigneSoldee() {
        BcLigne l = ligneBc(4, "10");
        when(brLignes.accepteeValidee(4L)).thenReturn(d("12")); // 10 + 2 de remplacement
        when(reclamations.findByBcLigneId(4L)).thenReturn(List.of(reclamation("2", "RESOLUE", "REMPLACEMENT")));
        assertEquals(0, q.rla(l).signum());
    }

    @Test
    void avoirAccepte_QuantiteAnnulee_LigneSoldeeSansRemplacement() {
        BcLigne l = ligneBc(5, "10");
        when(brLignes.accepteeValidee(5L)).thenReturn(d("10"));
        when(reclamations.findByBcLigneId(5L)).thenReturn(List.of(reclamation("2", "ACCEPTEE", "AVOIR")));
        assertEquals(0, q.conforme(l).compareTo(d("8")));
        assertEquals(0, q.annulee(5L).compareTo(d("2")));
        assertEquals(0, q.rla(l).signum());
    }

    @Test
    void reclamationAnnulee_NeCompteplus() {
        BcLigne l = ligneBc(6, "10");
        when(brLignes.accepteeValidee(6L)).thenReturn(d("10"));
        when(reclamations.findByBcLigneId(6L)).thenReturn(List.of(reclamation("2", "ANNULEE", null)));
        assertEquals(0, q.rla(l).signum());
        assertEquals(0, q.conforme(l).compareTo(d("10")));
    }

    @Test
    void quinzeChaises_6EnStock_9Achetees_ServiesAuFurEtAMesure() {
        Article a = new Article();
        a.setId(1L);
        DaLigne l = new DaLigne();
        l.setId(10L);
        l.setArticle(a);
        l.setQuantiteDemandee(d("15"));
        l.setQuantiteStock(d("6"));
        l.setQuantiteAAcheter(d("9"));
        when(mouvements.sommeReference(eq(QuantitesAchatService.REF_DA_LIGNE), eq(10L), anyList())).thenReturn(BigDecimal.ZERO);
        when(bcLignes.actives(10L)).thenReturn(List.of());
        assertEquals(0, q.aServir(l).compareTo(d("6")), "avant achat : seules les 6 chaises du stock sont à servir");

        // 6 chaises déjà remises (sortie = mouvement négatif), puis 9 reçues conformes
        when(mouvements.sommeReference(eq(QuantitesAchatService.REF_DA_LIGNE), eq(10L), anyList())).thenReturn(d("-6"));
        BcLigne bc = ligneBc(7, "9");
        when(brLignes.accepteeValidee(7L)).thenReturn(d("9"));
        when(bcLignes.actives(10L)).thenReturn(List.of(bc));
        assertEquals(0, q.distribue(10L).compareTo(d("6")));
        assertEquals(0, q.aServir(l).compareTo(d("9")), "après réception : les 9 chaises achetées restent à remettre");
    }

    @Test
    void chaiseRemboursee_ParAvoir_LaLigneDeDaEstServieAvec14Sur15() {
        Article a = new Article();
        a.setId(1L);
        DaLigne l = new DaLigne();
        l.setId(11L);
        l.setArticle(a);
        l.setQuantiteDemandee(d("15"));
        l.setQuantiteStock(d("6"));
        l.setQuantiteAAcheter(d("9"));
        BcLigne bc = ligneBc(8, "9");
        when(bcLignes.actives(11L)).thenReturn(List.of(bc));
        when(brLignes.accepteeValidee(8L)).thenReturn(d("9"));
        // 15 remises, puis 1 chaise détériorée rendue par le département et soldée par un avoir
        when(mouvements.sommeReference(eq(QuantitesAchatService.REF_DA_LIGNE), eq(11L), anyList())).thenReturn(d("-14"));
        when(reclamations.findByBcLigneId(8L)).thenReturn(List.of(reclamation("1", "ACCEPTEE", "REMPLACEMENT")));
        assertEquals(false, q.ligneServie(l), "remplacement attendu : la ligne n'est pas servie");
        when(reclamations.findByBcLigneId(8L)).thenReturn(List.of(reclamation("1", "RESOLUE", "AVOIR")));
        assertEquals(0, q.annuleeDaLigne(11L).compareTo(d("1")));
        assertEquals(0, q.aServir(l).signum());
        assertEquals(true, q.ligneServie(l), "14 remises + 1 annulée par avoir = 15 demandées");
    }
}
