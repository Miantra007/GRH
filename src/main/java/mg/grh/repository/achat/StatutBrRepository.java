package mg.grh.repository.achat;
import mg.grh.model.achat.StatutBr; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface StatutBrRepository extends JpaRepository<StatutBr,Integer> { Optional<StatutBr> findByLibelle(String libelle); }
