package mg.grh;

import mg.grh.dto.achat.LigneReception;
import mg.grh.model.achat.Article;
import mg.grh.model.achat.BcLigne;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/** Module 6 : exemples de reste à livrer du document PROCESSUS_ACHAT_complet. */
class ResteALivrerTest {

    private BcLigne ligne() {
        Article a = new Article(); a.setDesignation("Article X");
        BcLigne l = new BcLigne(); l.setId(1); l.setArticle(a); l.setLigneClose(false);
        return l;
    }
    private BigDecimal d(String v) { return new BigDecimal(v); }

    @Test
    void exempleSimple_10CommandeesEt5Recues_donneUnRalDe5() {
        LigneReception l = new LigneReception(ligne(), d("10"), d("5"), d("5"));
        assertEquals(0, l.getRal().compareTo(d("5")));
        assertFalse(l.estSoldee());
    }

    @Test
    void plusieursLivraisons_60Recues5Refusees_donne55AcceptesEtRal45() {
        LigneReception apresBr1 = new LigneReception(ligne(), d("100"), d("60"), d("55"));
        assertEquals(0, apresBr1.getQteAcceptee().compareTo(d("55")));
        assertEquals(0, apresBr1.getRal().compareTo(d("45")));
        assertFalse(apresBr1.estSoldee());

        // BR n°2 : 45 acceptées -> cumul 100, la ligne est soldée
        LigneReception apresBr2 = new LigneReception(ligne(), d("100"), d("105"), d("100"));
        assertEquals(0, apresBr2.getRal().compareTo(BigDecimal.ZERO));
        assertTrue(apresBr2.estSoldee());
    }

    @Test
    void leRalNeDevientJamaisNegatif_etLeSurplusEstSignale() {
        LigneReception l = new LigneReception(ligne(), d("10"), d("15"), d("15"));
        assertEquals(0, l.getRal().compareTo(BigDecimal.ZERO));
        assertTrue(l.aSurplus());
    }
}
