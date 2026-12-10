package mg.grh.repository.achat;
import mg.grh.model.achat.PrioriteChoix;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface PrioriteChoixRepository extends JpaRepository<PrioriteChoix, Integer> { Optional<PrioriteChoix> findByLibelle(String libelle); }
