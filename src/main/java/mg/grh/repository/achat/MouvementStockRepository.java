package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MouvementStockRepository extends JpaRepository<MouvementStock, Long> {
    /** Solde d'un article pour un statut de stock = somme(quantite * signe). */
    @Query("""
        select coalesce(sum(case when m.signe.code = '-1' then -m.quantite else m.quantite end), 0)
        from MouvementStock m where m.article.id = :article and m.statutStock.code = :statut""")
    BigDecimal solde(@Param("article") Long articleId, @Param("statut") String statutStock);

    /** Somme signée des mouvements d'un type donné rattachés à une pièce (ex. distributions d'une ligne de DA). */
    @Query("""
        select coalesce(sum(case when m.signe.code = '-1' then -m.quantite else m.quantite end), 0)
        from MouvementStock m where m.referenceType = :type and m.referenceId = :id and m.typeMouvement.code in :mouvements""")
    BigDecimal sommeReference(@Param("type") String referenceType, @Param("id") Long referenceId,
                              @Param("mouvements") Collection<String> typesMouvement);

    List<MouvementStock> findTop200ByOrderByDateMouvementDescIdDesc();
    List<MouvementStock> findByArticleIdOrderByDateMouvementDescIdDesc(Long articleId);
}
