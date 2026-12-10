package mg.grh.repository.achat;
import mg.grh.model.achat.DemandeAchat;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface DemandeAchatRepository extends JpaRepository<DemandeAchat, Integer> {
    List<DemandeAchat> findByCreateurIdOrderByDateCreationDesc(Integer createurId);
    /** DA du département dont ce responsable est le directeur, dans un statut donné (module 1). */
    List<DemandeAchat> findByDepartementDirecteurIdAndStatutDaLibelleOrderByDateCreationAsc(Integer directeurId, String statut);
    List<DemandeAchat> findByStatutDaLibelleOrderByDateSoumissionAsc(String statut);
}
