package mg.grh.repository.achat;

import mg.grh.model.achat.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DemandeAchatRepository extends JpaRepository<DemandeAchat, Long> {
    List<DemandeAchat> findByCreateurIdOrderByDateCreationDesc(Integer createurId);
    List<DemandeAchat> findByDepartementIdInOrderByDateCreationDesc(Collection<Integer> departementIds);
    List<DemandeAchat> findByStatutCodeOrderByDateSoumissionAsc(String statut);
    List<DemandeAchat> findByStatutCodeInOrderByDateCreationDesc(Collection<String> statuts);
    List<DemandeAchat> findAllByOrderByDateCreationDesc();

    /** Montant engagé sur un centre de coût : total HT des BC non annulés des DA de ce centre. */
    @Query("""
        select coalesce(sum(l.quantite * l.prixUnitaire), 0) from BcLigne l
        where l.bonCommande.demande.centreCout.id = :centre and l.bonCommande.statut.code <> 'ANNULE'
          and year(l.bonCommande.dateBc) = :annee""")
    BigDecimal montantEngage(@Param("centre") Long centreCoutId, @Param("annee") int annee);
}
