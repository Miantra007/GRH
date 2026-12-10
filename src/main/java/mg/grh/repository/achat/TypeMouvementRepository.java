package mg.grh.repository.achat;
import mg.grh.model.achat.TypeMouvement;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface TypeMouvementRepository extends JpaRepository<TypeMouvement, Integer> { Optional<TypeMouvement> findByLibelle(String libelle); }
