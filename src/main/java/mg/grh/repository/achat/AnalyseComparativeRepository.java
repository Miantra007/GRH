package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AnalyseComparativeRepository extends JpaRepository<AnalyseComparative, Long> {
    List<AnalyseComparative> findByConsultationIdOrderByDateAnalyseDescIdDesc(Long consultationId);
    Optional<AnalyseComparative> findFirstByConsultationIdAndStatutCodeOrderByDateAnalyseDescIdDesc(Long consultationId, String statut);
}
