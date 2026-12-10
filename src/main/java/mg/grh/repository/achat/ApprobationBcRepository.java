package mg.grh.repository.achat;
import mg.grh.model.achat.ApprobationBc; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface ApprobationBcRepository extends JpaRepository<ApprobationBc,Integer> {
 List<ApprobationBc> findByVersionIdOrderByNiveauNiveauAsc(Integer versionId);
}
