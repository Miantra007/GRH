package mg.grh.repository.achat;
import mg.grh.model.achat.BonLivraison; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface BonLivraisonRepository extends JpaRepository<BonLivraison,Integer> {
 List<BonLivraison> findByBonCommandeIdOrderByDateLivraisonAscIdAsc(Integer bcId);
 boolean existsByBonCommandeIdAndNumeroBlFournisseur(Integer bcId,String numero);
}
