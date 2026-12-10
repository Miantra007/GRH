package mg.grh.service.achat;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import mg.grh.model.achat.ref.RefAchat;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Accès aux tables de référence (ref_*) du schéma achat.
 * Le backend travaille avec les CODES (BROUILLON, VALIDE...) et fournit l'identifiant
 * correspondant : aucun identifiant de référence n'est écrit en dur dans le code.
 */
@Service
public class ReferenceAchatService {

    @PersistenceContext
    private EntityManager em;

    @Transactional(readOnly = true)
    public <T extends RefAchat> T ref(Class<T> type, String code) {
        return em.createQuery("select r from " + type.getSimpleName() + " r where r.code = :c", type)
                .setParameter("c", code).getResultStream().findFirst()
                .orElseThrow(() -> new IllegalStateException("La valeur « " + code + " » est absente de la table de référence "
                        + type.getSimpleName() + " : exécutez db/achat/schema_achat_final_postgresql.sql."));
    }

    @Transactional(readOnly = true)
    public <T extends RefAchat> List<T> liste(Class<T> type) {
        return em.createQuery("select r from " + type.getSimpleName() + " r order by r.id", type).getResultList();
    }

    @Transactional(readOnly = true)
    public <T extends RefAchat> T parId(Class<T> type, Long id) {
        T valeur = id == null ? null : em.find(type, id);
        if (valeur == null) throw new IllegalArgumentException("Valeur de référence invalide (" + type.getSimpleName() + ").");
        return valeur;
    }
}
