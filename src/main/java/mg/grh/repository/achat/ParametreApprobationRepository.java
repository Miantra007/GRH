package mg.grh.repository.achat;

import mg.grh.model.achat.ParametreApprobation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ParametreApprobationRepository extends JpaRepository<ParametreApprobation, Integer> {
    Optional<ParametreApprobation> findTopByOrderByDateEffetDescIdDesc();
}
