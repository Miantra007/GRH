package mg.grh.repository.achat;
import mg.grh.model.achat.BonReception; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface BonReceptionRepository extends JpaRepository<BonReception,Integer> {
 List<BonReception> findAllByOrderByDateReceptionDescIdDesc();
 List<BonReception> findByBonCommandeIdOrderByIdAsc(Integer bcId);
 boolean existsByBonCommandeIdAndStatutBrLibelle(Integer bcId,String statut);
 default boolean existeReceptionValideeAvecBl(Integer bcId) {
  return findByBonCommandeIdOrderByIdAsc(bcId).stream().anyMatch(br -> br.estValide() && br.getBonLivraison() != null);
 }
}
