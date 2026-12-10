package mg.grh.service.achat;

import java.time.Year;
import java.util.UUID;

/** Numérotation des pièces achat : PREFIXE-ANNEE-00001, calculée à partir de l'identifiant généré. */
public final class NumeroAchat {
    private NumeroAchat() { }

    /** Valeur technique temporaire (unique, non nulle) avant de connaître l'identifiant. */
    public static String temporaire() {
        return "TMP-" + UUID.randomUUID().toString().substring(0, 20);
    }

    public static String numero(String prefixe, Long id) {
        return prefixe + "-" + Year.now().getValue() + "-" + String.format("%05d", id);
    }
}
