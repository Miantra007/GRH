package mg.grh.repository.achat;
import mg.grh.model.achat.BrLigne;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal; import java.util.List;
public interface BrLigneRepository extends JpaRepository<BrLigne,Integer> {
 /** 6.3 / 5.7 : cumul des quantités acceptées sur les réceptions VALIDÉES d'une ligne de BC. */
 @Query("select coalesce(sum(l.qteAcceptee),0) from BrLigne l where l.bcLigne.id = :bcLigneId and l.bonReception.statutBr.libelle = 'VALIDE'")
 BigDecimal cumulAccepte(@Param("bcLigneId") Integer bcLigneId);
 /** Cumul des quantités reçues (toutes réceptions validées confondues) d'une ligne de BC. */
 @Query("select coalesce(sum(l.qteRecue),0) from BrLigne l where l.bcLigne.id = :bcLigneId and l.bonReception.statutBr.libelle = 'VALIDE'")
 BigDecimal cumulRecu(@Param("bcLigneId") Integer bcLigneId);
 List<BrLigne> findByBonReceptionIdOrderByIdAsc(Integer brId);
}
