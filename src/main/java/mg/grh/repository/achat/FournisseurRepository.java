package mg.grh.repository.achat;
import mg.grh.model.achat.Fournisseur;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface FournisseurRepository extends JpaRepository<Fournisseur, Integer> { List<Fournisseur> findByActifTrueOrderByNomAsc(); }
