package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SeuilCritereRepository extends JpaRepository<SeuilCritere, Long> {
    /** Seuil en vigueur à une date : actif et dans sa période de validité (le plus récent l'emporte). */
    @Query("""
        select s from SeuilCritere s where s.codeCritere = :code and s.actif = true
          and s.dateDebutValidite <= :date and (s.dateFinValidite is null or s.dateFinValidite >= :date)
        order by s.dateDebutValidite desc, s.id desc""")
    List<SeuilCritere> enVigueur(@Param("code") String code, @Param("date") java.time.LocalDate date);

    List<SeuilCritere> findAllByOrderByCodeCritereAscDateDebutValiditeDescIdDesc();
}
