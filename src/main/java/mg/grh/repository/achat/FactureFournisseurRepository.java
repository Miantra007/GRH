package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FactureFournisseurRepository extends JpaRepository<FactureFournisseur, Long> {
    List<FactureFournisseur> findAllByOrderByIdDesc();
    List<FactureFournisseur> findByFournisseurIdOrderByIdDesc(Integer fournisseurId);
    List<FactureFournisseur> findByBonCommandeIdOrderByIdAsc(Long bcId);
    boolean existsByFournisseurIdAndNumeroFactureIgnoreCase(Integer fournisseurId, String numeroFacture);
}
