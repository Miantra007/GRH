package mg.grh.repository.achat;
import mg.grh.model.achat.FactureFournisseur; import org.springframework.data.jpa.repository.JpaRepository; import java.util.List;
public interface FactureFournisseurRepository extends JpaRepository<FactureFournisseur,Integer> {
 List<FactureFournisseur> findAllByOrderByDateFactureDescIdDesc();
 List<FactureFournisseur> findByBonCommandeIdOrderByIdAsc(Integer bcId);
 /** 7.7 : pas de doublon de facture pour un même fournisseur. */
 boolean existsByFournisseurIdAndNumeroFacture(Integer fournisseurId,String numeroFacture);
 List<FactureFournisseur> findByFournisseurIdOrderByDateFactureDescIdDesc(Integer fournisseurId);
}
