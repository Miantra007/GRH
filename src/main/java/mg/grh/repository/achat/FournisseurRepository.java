package mg.grh.repository.achat;
import mg.grh.model.achat.Fournisseur;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;
public interface FournisseurRepository extends JpaRepository<Fournisseur, Integer> {
 List<Fournisseur> findByActifTrueOrderByNomAsc();
 /** Le fournisseur rattaché à ce compte de connexion (rôle « Fournisseur »). */
 Optional<Fournisseur> findByCompteId(Integer responsableId);
}
