package mg.grh.repository.achat;
import mg.grh.model.achat.Proforma;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface ProformaRepository extends JpaRepository<Proforma, Integer> { List<Proforma> findByDemandeAchatIdOrderByIdAsc(Integer daId); boolean existsByDemandeAchatIdAndFournisseurId(Integer daId, Integer fournisseurId); }
