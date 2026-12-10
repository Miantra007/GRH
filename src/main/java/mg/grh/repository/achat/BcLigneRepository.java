package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BcLigneRepository extends JpaRepository<BcLigne, Long> {
    @Query("select l from BcLigne l where l.daLigne.id = :daLigne and l.bonCommande.statut.code <> 'ANNULE'")
    List<BcLigne> actives(@Param("daLigne") Long daLigneId);
}
