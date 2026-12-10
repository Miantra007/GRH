package mg.grh.repository.achat;
import mg.grh.model.achat.StatutPaiement; import org.springframework.data.jpa.repository.JpaRepository; import java.util.Optional;
public interface StatutPaiementRepository extends JpaRepository<StatutPaiement,Integer> { Optional<StatutPaiement> findByLibelle(String libelle); }
