package mg.grh.repository.achat;
import mg.grh.model.achat.StatutBcVersion; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface StatutBcVersionRepository extends JpaRepository<StatutBcVersion,Integer> { Optional<StatutBcVersion> findByLibelle(String libelle); }
