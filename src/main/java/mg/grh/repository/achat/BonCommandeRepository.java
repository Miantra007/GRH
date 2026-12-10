package mg.grh.repository.achat;
import mg.grh.model.achat.BonCommande; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List; import java.util.Optional;
public interface BonCommandeRepository extends JpaRepository<BonCommande,Integer> {
 List<BonCommande> findAllByOrderByDateBcDesc();
 Optional<BonCommande> findByDemandeAchatId(Integer daId);
 boolean existsByDemandeAchatId(Integer daId);
 /** Bons de commande adressés à un fournisseur, pour son espace (module 4). */
 List<BonCommande> findByFournisseurIdOrderByDateBcDesc(Integer fournisseurId);
}
