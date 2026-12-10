package mg.grh.repository.achat;
import mg.grh.model.achat.DemandeAchat;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
public interface DemandeAchatRepository extends JpaRepository<DemandeAchat, Integer> {
    List<DemandeAchat> findByCreateurIdOrderByDateCreationDesc(Integer createurId);
    List<DemandeAchat> findByDepartementResponsableIdAndTypeDemandeLibelleAndStatutDaLibelleOrderByDateCreationAsc(Integer responsableId, String type, String statut);
    List<DemandeAchat> findByStatutDaLibelleOrderByDateSoumissionAsc(String statut);
}
