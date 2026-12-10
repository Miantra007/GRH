package mg.grh.repository.achat;

import mg.grh.model.achat.NiveauApprobation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface NiveauApprobationRepository extends JpaRepository<NiveauApprobation, Integer> {
    List<NiveauApprobation> findAllByOrderByNiveauAsc();
}
