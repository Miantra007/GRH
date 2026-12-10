package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SurplusReceptionRepository extends JpaRepository<SurplusReception, Long> {
    List<SurplusReception> findAllByOrderByIdDesc();
    List<SurplusReception> findByStatutCodeOrderByDateDemandeAsc(String statut);
    List<SurplusReception> findByBrLigneBonReceptionId(Long brId);

    @Query("select coalesce(sum(s.quantiteSurplus), 0) from SurplusReception s where s.brLigne.bcLigne.id = :ligne and s.statut.code = :statut")
    BigDecimal somme(@Param("ligne") Long bcLigneId, @Param("statut") String statut);
}
