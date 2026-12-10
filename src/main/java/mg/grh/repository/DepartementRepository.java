package mg.grh.repository;

import mg.grh.model.Departement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DepartementRepository extends JpaRepository<Departement, Integer> {

    /** Le département qui porte la fonction achat (un seul, garanti par un index unique). */
    Optional<Departement> findFirstByEstServiceAchatTrue();

    /** Départements dont ce responsable est le directeur. */
    List<Departement> findByDirecteurId(Integer directeurId);
}
