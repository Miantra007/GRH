package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ValidationDaRepository extends JpaRepository<ValidationDa, Long> {
    List<ValidationDa> findByDemandeIdOrderByDateDecisionAsc(Long demandeId);
    /** Une seule validation finale (APPROUVEE / REJETEE) par DA : contrôlé ici car l'index partiel du schéma ne se crée pas. */
    boolean existsByDemandeIdAndDecisionCodeIn(Long demandeId, Collection<String> codes);
}
