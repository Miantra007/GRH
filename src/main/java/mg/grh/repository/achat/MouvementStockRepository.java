package mg.grh.repository.achat;
import mg.grh.model.achat.MouvementStock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
public interface MouvementStockRepository extends JpaRepository<MouvementStock, Integer> {
 @Query("select coalesce(sum(m.quantite), 0) from MouvementStock m where m.article.id = :articleId and m.statutStock.libelle = 'DISPONIBLE'")
 BigDecimal stockDisponible(@Param("articleId") Integer articleId);
 boolean existsByDaLigneIdAndTypeMouvementLibelle(Integer ligneId, String type);
}
