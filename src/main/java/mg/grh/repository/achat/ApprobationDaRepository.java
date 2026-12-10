package mg.grh.repository.achat;

import mg.grh.model.achat.ApprobationDa;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ApprobationDaRepository extends JpaRepository<ApprobationDa, Integer> {
    List<ApprobationDa> findByDemandeAchatIdOrderByNiveauNiveauAsc(Integer daId);
    boolean existsByDemandeAchatIdAndNiveauNiveau(Integer daId, Integer niveau);
}
