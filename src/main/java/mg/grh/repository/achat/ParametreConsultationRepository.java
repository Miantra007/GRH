package mg.grh.repository.achat;
import mg.grh.model.achat.ParametreConsultation;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface ParametreConsultationRepository extends JpaRepository<ParametreConsultation, Integer> { Optional<ParametreConsultation> findTopByOrderByDateEffetDescIdDesc(); }
