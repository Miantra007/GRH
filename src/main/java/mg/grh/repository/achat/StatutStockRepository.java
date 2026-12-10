package mg.grh.repository.achat;
import mg.grh.model.achat.StatutStock;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface StatutStockRepository extends JpaRepository<StatutStock, Integer> { Optional<StatutStock> findByLibelle(String libelle); }
