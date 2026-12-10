package mg.grh.repository.achat;
import mg.grh.model.achat.StatutBc; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface StatutBcRepository extends JpaRepository<StatutBc,Integer> { Optional<StatutBc> findByLibelle(String libelle); }
