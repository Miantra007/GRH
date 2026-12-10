package mg.grh.repository.achat;
import mg.grh.model.achat.StatutRapprochement; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface StatutRapprochementRepository extends JpaRepository<StatutRapprochement,Integer> { Optional<StatutRapprochement> findByLibelle(String libelle); }
