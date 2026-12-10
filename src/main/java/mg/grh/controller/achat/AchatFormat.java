package mg.grh.controller.achat;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** Formatage utilisé par les pages achat : ${@fmt.ar(montant)}, ${@fmt.q(quantite)}, badges de statut. */
@Component("fmt")
public class AchatFormat {

    private static final Set<String> VERT = Set.of("APPROUVEE", "CONFIRME", "CONFIRMEE", "LIVRE", "VALIDE", "VALIDEE", "CONFORME", "RESOLUE",
            "ACCEPTE", "ACCEPTEE", "SELECTIONNE", "TERMINEE", "SOLDEE", "CLOTUREE", "REMIS_FOURNISSEUR", "A_REPONDU", "DANS_LES_SEUILS",
            "FOURNISSEUR_RETENU");
    private static final Set<String> ROUGE = Set.of("REJETEE", "ANNULEE", "ANNULE", "BLOQUEE", "REFUSEE", "REFUSE", "DEPASSEMENT",
            "NON_RETENU", "REJET");
    private static final Set<String> ORANGE = Set.of("BROUILLON", "A_CORRIGER", "EN_ATTENTE", "A_CONTROLER", "EXCEPTION", "PARTIELLEMENT_LIVRE",
            "PARTIELLEMENT_PAYEE", "REMPLACEMENT_EN_ATTENTE", "A_PAYER", "SANS_REPONSE", "PROPOSEE", "MODIFICATION_DEMANDEE");
    /** Libellés affichés pour les codes de statut (le code reste la valeur utilisée par le backend). */
    private static final Map<String, String> LIBELLES = Map.ofEntries(
            Map.entry("A_CORRIGER", "À corriger"), Map.entry("APPROUVEE", "Approuvée"), Map.entry("REJETEE", "Rejetée"),
            Map.entry("CLOTUREE", "Clôturée"), Map.entry("ANNULEE", "Annulée"), Map.entry("ANNULE", "Annulé"),
            Map.entry("TERMINEE", "Terminée"), Map.entry("VALIDEE", "Validée"), Map.entry("VALIDE", "Validé"),
            Map.entry("ENVOYE", "Envoyé"), Map.entry("ENVOYEE", "Envoyée"), Map.entry("CONFIRME", "Confirmé"),
            Map.entry("CONFIRMEE", "Confirmée"), Map.entry("PARTIELLEMENT_LIVRE", "Partiellement livré"), Map.entry("LIVRE", "Livré"),
            Map.entry("INVITE", "Invité"), Map.entry("A_REPONDU", "A répondu"), Map.entry("SANS_REPONSE", "Sans réponse"),
            Map.entry("REFUSE", "Refusé"), Map.entry("REFUSEE", "Refusée"), Map.entry("SELECTIONNE", "Sélectionné"),
            Map.entry("NON_RETENU", "Non retenu"), Map.entry("ACCEPTE", "Accepté"), Map.entry("ACCEPTEE", "Acceptée"),
            Map.entry("RESOLUE", "Résolue"), Map.entry("REMPLACEMENT_EN_ATTENTE", "Remplacement en attente"),
            Map.entry("EN_ATTENTE_REPONSE", "En attente de réponse"), Map.entry("REMIS_FOURNISSEUR", "Remis au fournisseur"),
            Map.entry("A_CONTROLER", "À contrôler"), Map.entry("BLOQUEE", "Bloquée"), Map.entry("EXCEPTION", "Acceptée en exception"),
            Map.entry("A_PAYER", "À payer"), Map.entry("PARTIELLEMENT_PAYEE", "Partiellement payée"), Map.entry("SOLDEE", "Soldée"),
            Map.entry("DANS_LES_SEUILS", "Dans les seuils"), Map.entry("DEPASSEMENT", "Dépassement de seuil"),
            Map.entry("PROPOSEE", "Proposée"), Map.entry("MODIFICATION_DEMANDEE", "Modification demandée"),
            Map.entry("EN_TRAITEMENT_ACHAT", "En traitement achat"), Map.entry("FOURNISSEUR_RETENU", "Fournisseur retenu"));
    private static final DateTimeFormatter JOUR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Montant en ariary : 10 000 000,00 */
    public String ar(Object v) {
        BigDecimal b = decimal(v);
        if (b == null) return "—";
        DecimalFormat f = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.FRANCE));
        return f.format(b.setScale(2, RoundingMode.HALF_UP)).replace(' ', ' ').replace(' ', ' ');
    }

    /** Quantité sans zéros inutiles : 10 au lieu de 10.000 */
    public String q(Object v) {
        BigDecimal b = decimal(v);
        return b == null ? "—" : b.stripTrailingZeros().toPlainString();
    }

    public String pct(Object v) {
        BigDecimal b = decimal(v);
        return b == null ? "—" : b.setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') + " %";
    }

    public String d(Object v) {
        if (v == null) return "—";
        if (v instanceof LocalDate ld) return ld.format(JOUR);
        if (v instanceof LocalDateTime ldt) return ldt.format(HEURE);
        if (v instanceof java.sql.Timestamp ts) return ts.toLocalDateTime().format(HEURE);
        if (v instanceof java.sql.Date sd) return sd.toLocalDate().format(JOUR);
        return v.toString();
    }

    public String classe(Object code) {
        String c = code == null ? "" : code.toString();
        return VERT.contains(c) ? "valide" : ROUGE.contains(c) ? "retard" : ORANGE.contains(c) ? "cree" : "signe";
    }

    public String statut(Object code) {
        if (code == null) return "—";
        String libelle = LIBELLES.get(code.toString());
        if (libelle != null) return libelle;
        String c = code.toString().replace('_', ' ').toLowerCase(Locale.FRENCH);
        return c.isEmpty() ? c : Character.toUpperCase(c.charAt(0)) + c.substring(1);
    }

    private static BigDecimal decimal(Object v) {
        if (v == null) return null;
        if (v instanceof BigDecimal b) return b;
        if (v instanceof Number n) return new BigDecimal(n.toString());
        return null;
    }

    /** Réponse HTTP pour afficher / télécharger un document original. */
    public static ResponseEntity<Resource> document(Path fichier, String typeMime, String nom) {
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(typeMime))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + nom + "\"")
                .body(new FileSystemResource(fichier));
    }
}
