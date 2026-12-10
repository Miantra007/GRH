package mg.grh.repository.achat;
import mg.grh.model.achat.TypeDemande;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;
public interface TypeDemandeRepository extends JpaRepository<TypeDemande, Integer> { Optional<TypeDemande> findByLibelle(String libelle); }
