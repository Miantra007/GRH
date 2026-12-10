package mg.grh.service.achat;

import mg.grh.model.achat.CritereComparaison;
import mg.grh.model.achat.SeuilCritere;
import mg.grh.repository.achat.CritereComparaisonRepository;
import mg.grh.repository.achat.SeuilCritereRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

/**
 * Pondérations (score multicritère) et seuils de tolérance, définis par l'entreprise (DG).
 * Un seuil n'est jamais écrasé : l'ancien est clôturé (date de fin) et un nouveau est créé.
 * Les analyses déjà faites gardent leur photographie (analyse_comparative_critere).
 */
@Service
public class ParametresComparaisonService {

    private final CritereComparaisonRepository criteres;
    private final SeuilCritereRepository seuils;
    private final JournalAchatService journal;

    public ParametresComparaisonService(CritereComparaisonRepository criteres, SeuilCritereRepository seuils, JournalAchatService journal) {
        this.criteres = criteres; this.seuils = seuils; this.journal = journal;
    }

    @Transactional(readOnly = true)
    public List<CritereComparaison> criteres() { return criteres.findAllByOrderByIdAsc(); }

    @Transactional(readOnly = true)
    public Map<String, SeuilCritere> seuilsEnVigueur() {
        Map<String, SeuilCritere> r = new LinkedHashMap<>();
        criteres().forEach(c -> seuils.enVigueur(c.getCode(), LocalDate.now()).stream().findFirst().ifPresent(s -> r.put(c.getCode(), s)));
        return r;
    }

    @Transactional(readOnly = true)
    public List<SeuilCritere> historiqueSeuils() { return seuils.findAllByOrderByCodeCritereAscDateDebutValiditeDescIdDesc(); }

    @Transactional
    public void enregistrer(Map<String, BigDecimal> poids, Map<String, BigDecimal> valeursSeuils, Integer userId) {
        List<String> changements = new ArrayList<>();
        for (CritereComparaison c : criteres()) {
            BigDecimal p = poids.get(c.getCode());
            if (p != null && p.compareTo(c.getPoids()) != 0) {
                if (p.signum() < 0 || p.compareTo(BigDecimal.valueOf(100)) > 0) throw new IllegalArgumentException("Pondération entre 0 et 100.");
                changements.add("poids " + c.getCode() + " " + c.getPoids().stripTrailingZeros().toPlainString() + " → " + p.stripTrailingZeros().toPlainString());
                c.setPoids(p);
                criteres.save(c);
            }
        }
        BigDecimal total = criteres().stream().filter(CritereComparaison::getActif).map(CritereComparaison::getPoids).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(BigDecimal.valueOf(100)) != 0) throw new IllegalArgumentException("La somme des pondérations actives doit faire 100 (actuellement " + total.stripTrailingZeros().toPlainString() + ").");
        Map<String, SeuilCritere> actuels = seuilsEnVigueur();
        for (Map.Entry<String, BigDecimal> e : valeursSeuils.entrySet()) {
            SeuilCritere actuel = actuels.get(e.getKey());
            if (actuel == null || e.getValue() == null || e.getValue().compareTo(actuel.getValeurSeuil()) == 0) continue;
            if (e.getValue().signum() < 0) throw new IllegalArgumentException("Un seuil ne peut pas être négatif.");
            LocalDate aujourdHui = LocalDate.now();
            if (actuel.getDateDebutValidite().isBefore(aujourdHui)) actuel.setDateFinValidite(aujourdHui.minusDays(1));
            else actuel.setActif(false); // créé aujourd'hui : désactivé, pas de période vide
            seuils.save(actuel);
            SeuilCritere nouveau = new SeuilCritere();
            nouveau.setCodeCritere(e.getKey());
            nouveau.setValeurSeuil(e.getValue());
            nouveau.setUnite(actuel.getUnite());
            nouveau.setDateDebutValidite(aujourdHui);
            nouveau.setCommentaire("Modifié par la DG");
            seuils.save(nouveau);
            changements.add("seuil " + e.getKey() + " " + actuel.getValeurSeuil().stripTrailingZeros().toPlainString() + " → " + e.getValue().stripTrailingZeros().toPlainString());
        }
        if (!changements.isEmpty()) journal.historiser("PARAMETRES_COMPARAISON", 0L, "MODIFICATION", userId, String.join(" ; ", changements));
    }
}
