package mg.grh.repository.achat;
import mg.grh.model.achat.BcLigne; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface BcLigneRepository extends JpaRepository<BcLigne,Integer> {
 List<BcLigne> findByBonCommandeIdOrderByIdAsc(Integer bcId);
}
