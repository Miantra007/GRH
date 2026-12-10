package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface BrLigneRepository extends JpaRepository<BrLigne, Long> {
    /** Cumul accepté sur les BR validés d'une ligne de BC. */
    @Query("""
        select coalesce(sum(l.quantiteAcceptee), 0) from BrLigne l
        where l.bcLigne.id = :ligne and l.bonReception.statut.code = 'VALIDE'""")
    BigDecimal accepteeValidee(@Param("ligne") Long bcLigneId);

    /** Cumul reçu (toutes quantités) sur les BR validés d'une ligne de BC. */
    @Query("""
        select coalesce(sum(l.quantiteRecue), 0) from BrLigne l
        where l.bcLigne.id = :ligne and l.bonReception.statut.code = 'VALIDE'""")
    BigDecimal recueValidee(@Param("ligne") Long bcLigneId);

    @Query("""
        select coalesce(sum(l.quantiteQuarantaine), 0) from BrLigne l
        where l.bcLigne.id = :ligne and l.bonReception.statut.code = 'VALIDE'""")
    BigDecimal quarantaineValidee(@Param("ligne") Long bcLigneId);
}
