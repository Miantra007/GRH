package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ConsultationFournisseurRepository extends JpaRepository<ConsultationFournisseur, Long> {
    List<ConsultationFournisseur> findByFournisseurIdOrderByConsultationDateCreationDesc(Integer fournisseurId);
    boolean existsByConsultationIdAndFournisseurId(Long consultationId, Integer fournisseurId);
}
