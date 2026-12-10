package mg.grh.repository.achat;
import mg.grh.model.achat.ToleranceFacture; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface ToleranceFactureRepository extends JpaRepository<ToleranceFacture,Integer> {
 /** 7.3 : la tolérance la plus récente fait foi, l'historique est conservé. */
 Optional<ToleranceFacture> findTopByOrderByDateEffetDescIdDesc();
}
