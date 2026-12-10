package mg.grh.repository.achat;
import mg.grh.model.achat.BcVersion; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List; import java.util.Optional;
public interface BcVersionRepository extends JpaRepository<BcVersion,Integer> {
 List<BcVersion> findByBonCommandeIdOrderByNoVersionDesc(Integer bcId);
 Optional<BcVersion> findTopByBonCommandeIdOrderByNoVersionDesc(Integer bcId);
}
