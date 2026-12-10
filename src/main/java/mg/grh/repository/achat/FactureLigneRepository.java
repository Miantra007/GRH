package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface FactureLigneRepository extends JpaRepository<FactureLigne, Long> {
    /** Quantité déjà facturée sur une ligne de BC par les autres factures non annulées. */
    @Query("""
        select coalesce(sum(l.quantiteFacturee), 0) from FactureLigne l
        where l.bcLigne.id = :ligne and l.facture.statutControle.code <> 'ANNULEE' and l.facture.id <> :facture""")
    BigDecimal dejaFacturee(@Param("ligne") Long bcLigneId, @Param("facture") Long factureExclue);
}
