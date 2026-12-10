package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BonCommandeRepository extends JpaRepository<BonCommande, Long> {
    List<BonCommande> findAllByOrderByIdDesc();
    List<BonCommande> findByFournisseurIdAndStatutCodeNotOrderByIdDesc(Integer fournisseurId, String statutExclu);
    List<BonCommande> findByDemandeIdOrderByIdAsc(Long demandeId);
    List<BonCommande> findByStatutCodeInOrderByIdDesc(Collection<String> statuts);
    boolean existsByDevisIdAndStatutCodeNot(Long devisId, String statutExclu);
}
