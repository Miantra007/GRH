package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReclamationRepository extends JpaRepository<Reclamation, Long> {
    List<Reclamation> findAllByOrderByIdDesc();
    List<Reclamation> findByBcLigneId(Long bcLigneId);
    List<Reclamation> findByBrLigneId(Long brLigneId);
    List<Reclamation> findByFournisseurIdAndStatutCodeNotOrderByIdDesc(Integer fournisseurId, String statutExclu);
    List<Reclamation> findByBcLigneBonCommandeIdAndStatutCode(Long bcId, String statut);
    List<Reclamation> findByBcLigneDaLigneDemandeDepartementIdInOrderByIdDesc(Collection<Integer> departementIds);
}
