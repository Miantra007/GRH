package mg.grh.repository.achat;
import mg.grh.model.achat.StatutDa;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface StatutDaRepository extends JpaRepository<StatutDa, Integer> { Optional<StatutDa> findByLibelle(String libelle); }
