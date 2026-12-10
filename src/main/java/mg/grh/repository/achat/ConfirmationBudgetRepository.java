package mg.grh.repository.achat;

import mg.grh.model.achat.ConfirmationBudget;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface ConfirmationBudgetRepository extends JpaRepository<ConfirmationBudget, Integer> {
    Optional<ConfirmationBudget> findTopByDemandeAchatIdOrderByDateConfirmationDescIdDesc(Integer daId);
}
