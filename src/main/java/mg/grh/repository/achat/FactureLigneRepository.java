package mg.grh.repository.achat;
import mg.grh.model.achat.FactureLigne;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
public interface FactureLigneRepository extends JpaRepository<FactureLigne,Integer> {
 /**
  * 7.7 : quantités déjà facturées sur une ligne de BC par les AUTRES factures non annulées,
  * en excluant celles qui sont bloquées (elles ne consomment pas la quantité facturable).
  */
 @Query("""
        select coalesce(sum(l.quantiteFacturee),0) from FactureLigne l
        where l.bcLigne.id = :bcLigneId and l.facture.id <> :factureId
          and l.facture.annulee = false and l.facture.statutRapprochement.libelle <> 'BLOQUEE'
        """)
 BigDecimal cumulDejaFacture(@Param("bcLigneId") Integer bcLigneId,@Param("factureId") Integer factureId);
}
