package mg.grh.repository.achat;
import mg.grh.model.achat.Proforma;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface ProformaRepository extends JpaRepository<Proforma, Integer> {
 List<Proforma> findByDemandeAchatIdOrderByIdAsc(Integer daId);
 boolean existsByDemandeAchatIdAndFournisseurId(Integer daId, Integer fournisseurId);
 /** L'offre déjà déposée par ce fournisseur sur cette DA, s'il y en a une. */
 Optional<Proforma> findByDemandeAchatIdAndFournisseurId(Integer daId, Integer fournisseurId);
}
