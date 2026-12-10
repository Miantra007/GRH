package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DaLigneRepository extends JpaRepository<DaLigne, Long> {
    /** Lignes des DA en cours de traitement achat : elles réservent le stock prévu ou reçu pour elles. */
    @Query("select l from DaLigne l where l.demande.statut.code = 'EN_TRAITEMENT_ACHAT' order by l.demande.dateSoumission, l.id")
    List<DaLigne> lignesEnTraitement();

    @Query("select l from DaLigne l where l.article.id = :article and l.demande.statut.code = 'EN_TRAITEMENT_ACHAT'")
    List<DaLigne> lignesEnTraitementParArticle(@Param("article") Long articleId);
}
