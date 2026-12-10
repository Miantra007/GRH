package mg.grh.model.achat.ref;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import lombok.Getter;
import lombok.Setter;

/**
 * Base commune des tables de référence du schéma achat (ref_*) : un identifiant,
 * un code stable (utilisé par le backend) et un libellé affiché.
 * Les tables métier ne stockent que l'identifiant ; le code est résolu par
 * {@link mg.grh.service.achat.ReferenceAchatService}.
 */
@MappedSuperclass
@Getter
@Setter
public abstract class RefAchat {

    @Column(name = "code", nullable = false, unique = true)
    private String code;

    @Column(name = "libelle", nullable = false)
    private String libelle;

    public abstract Long getId();

    /** Vrai si cette valeur de référence porte ce code. */
    public boolean est(String c) {
        return code != null && code.equals(c);
    }

    @Override
    public String toString() {
        return code;
    }
}
